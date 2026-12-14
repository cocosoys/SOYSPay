package com.github.cocosoys.mc.soyspay.store;

import com.github.cocosoys.mc.soyspay.channel.PayNotify;
import com.github.cocosoys.mc.soyspay.spring.entity.OrderCreateRequest;
import com.github.cocosoys.mc.soyspay.spring.entity.po.PayOrder;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 收款订单存储：内存缓存 + 磁盘持久化（每个订单一个 {@code .properties} 文件）。
 *
 * <p>选择 Properties 而非引入 ORM/JSON 库：零额外依赖、可读、原子替换。
 * 订单量不大的收款场景足够；后续若需复杂查询可平滑替换为 SOYSHTTPOverMC 的 DataStorage。</p>
 */
public class OrderStore {

    /** 交易码前缀：与客户侧 shop.html 输入框 placeholder（PAY-yyyyMMdd-XXXXXX）保持一致。 */
    private static final String ORDER_NO_PREFIX = "PAY-";
    /** 交易码后缀长度（6 位，约 8.9 亿组合/天）。 */
    private static final int ORDER_NO_SUFFIX_LEN = 6;
    /** 后缀字符表：去掉易混的 0/1/I/L/O，便于用户口述与手工输入。 */
    private static final char[] ORDER_NO_ALPHABET = "23456789ABCDEFGHJKMNPQRSTUVWXYZ".toCharArray();
    /** 日期段格式（yyyyMMdd，非线程安全 SimpleDateFormat 的替代）。 */
    private static final DateTimeFormatter ORDER_NO_DATE = DateTimeFormatter.ofPattern("yyyyMMdd");
    /** 交易码随机源（SecureRandom，替代可预测的 Math.random）。 */
    private static final SecureRandom ORDER_NO_RANDOM = new SecureRandom();

    private final File ordersDir;
    private final ConcurrentHashMap<String, PayOrder> cache = new ConcurrentHashMap<String, PayOrder>();
    /** 渠道单号 → 交易码索引（渠道回调只带自身单号时定位订单）。 */
    private final ConcurrentHashMap<String, String> channelIndex = new ConcurrentHashMap<String, String>();
    private final Object writeLock = new Object();
    /**
     * 订单有效期（秒），超时 PENDING 惰性转 EXPIRED。
     *
     * <p>不设代码默认值：唯一事实源是 config.yml，由
     * {@code SoysPayExpansion#reloadConfig()} 经 {@code setExpireSeconds} 注入；
     * 未注入（0）时 {@link #touchExpired} 不做过期判定，避免出现第二份 600。</p>
     */
    private long expireSeconds;

    public OrderStore() {
        JavaPlugin plugin = JavaPlugin.getProvidingPlugin(OrderStore.class);
        this.ordersDir = new File(plugin.getDataFolder(), "orders");
        if (!ordersDir.exists()) {
            ordersDir.mkdirs();
        }
        preload();
    }

    /** 启动预加载：把磁盘上的订单文件读入内存缓存。 */
    private void preload() {
        File[] files = ordersDir.listFiles(new java.io.FilenameFilter() {
            @Override
            public boolean accept(File dir, String name) {
                return name.endsWith(".properties");
            }
        });
        if (files == null) {
            return;
        }
        for (File f : files) {
            PayOrder o = readFromFile(f);
            if (o != null && o.getOrderNo() != null) {
                cache.put(o.getOrderNo(), o);
                indexChannelOrder(o);
            }
        }
    }

    /** 创建并落库一笔收款订单，返回交易码。 */
    public String createOrder(OrderCreateRequest req) {
        String orderNo = genOrderNo();
        PayOrder o = new PayOrder();
        o.setOrderNo(orderNo);
        o.setPayee(req.getPayee());
        o.setIntermediary(req.getIntermediary());
        String amtStr = req.getAmount() == null ? "0" : req.getAmount().trim();
        BigDecimal amt = new BigDecimal(amtStr).setScale(2, RoundingMode.HALF_UP);
        o.setAmount(amt);
        String ch = req.getChannel();
        o.setChannel(ch == null || ch.trim().isEmpty() ? "mock" : ch.trim().toLowerCase());
        o.setStatus(PayOrder.Status.PENDING);
        o.setCreatedAt(System.currentTimeMillis());
        o.setNote(req.getNote());
        cache.put(orderNo, o);
        save(o);
        return orderNo;
    }

    /** 取订单（缓存优先，惰性处理过期）。 */
    public PayOrder get(String orderNo) {
        if (orderNo == null) {
            return null;
        }
        PayOrder o = cache.get(orderNo.trim());
        return touchExpired(o);
    }

    /** 全量快照（只读，供分页/统计遍历）。 */
    public List<PayOrder> snapshot() {
        List<PayOrder> list = new ArrayList<PayOrder>(cache.values());
        // 惰性过期：遍历时顺带落库
        for (PayOrder o : list) {
            touchExpired(o);
        }
        return list;
    }

    /** 关单：PENDING → CLOSED（终态，已 PAID/EXPIRED 拒绝）。 */
    public boolean close(String orderNo) {
        if (orderNo == null) {
            return false;
        }
        PayOrder o = cache.get(orderNo.trim());
        if (o == null) {
            return false;
        }
        o = touchExpired(o);
        if (o.getStatus() != PayOrder.Status.PENDING) {
            return false;
        }
        o.setStatus(PayOrder.Status.CLOSED);
        save(o);
        return true;
    }

    /**
     * 设置有效期（秒），供 config.yml 装载时注入。
     *
     * <p>非正数直接忽略（保持原值），不在此处造默认值——兜底只允许出现在
     * {@code SoysPayDefaults#orderExpireSeconds(Plugin)}。</p>
     */
    public void setExpireSeconds(long seconds) {
        if (seconds > 0) {
            this.expireSeconds = seconds;
        }
    }

    /** 当前生效的订单有效期（秒）；0 = 尚未注入配置（不做过期判定）。 */
    public long getExpireSeconds() {
        return expireSeconds;
    }

    /** 惰性过期：PENDING 且超时时落库为 EXPIRED。 */
    private PayOrder touchExpired(PayOrder o) {
        if (o != null
                && o.getStatus() == PayOrder.Status.PENDING
                && expireSeconds > 0
                && o.getCreatedAt() > 0
                && System.currentTimeMillis() - o.getCreatedAt() > expireSeconds * 1000L) {
            o.setStatus(PayOrder.Status.EXPIRED);
            save(o);
        }
        return o;
    }

    /** 渠道回调只带渠道单号时，经索引定位订单。 */
    public PayOrder findByChannelOrderNo(String channelOrderNo) {
        if (channelOrderNo == null || channelOrderNo.trim().isEmpty()) {
            return null;
        }
        String orderNo = channelIndex.get(channelOrderNo.trim());
        return orderNo == null ? null : cache.get(orderNo);
    }

    /** 根据渠道回调推进状态机到 PAID。 */
    public boolean markPaid(String orderNo, PayNotify notify) {
        if (orderNo == null) {
            return false;
        }
        PayOrder o = cache.get(orderNo.trim());
        if (o == null) {
            return false;
        }
        if (o.getStatus() != PayOrder.Status.PENDING) {
            return false;
        }
        o.setStatus(PayOrder.Status.PAID);
        o.setPaidAt(System.currentTimeMillis());
        o.setPayerId(notify.getPayerId());
        if (notify.getChannelOrderNo() != null) {
            o.setChannelOrderNo(notify.getChannelOrderNo());
        }
        save(o);
        return true;
    }

    /** 重新落库（预下单回写 payUrl / channelOrderNo 后调用）。 */
    public void save(PayOrder order) {
        indexChannelOrder(order);
        synchronized (writeLock) {
            Properties p = new Properties();
            p.setProperty("orderNo", nz(order.getOrderNo()));
            p.setProperty("payee", nz(order.getPayee()));
            p.setProperty("intermediary", nz(order.getIntermediary()));
            p.setProperty("amount", order.getAmount() == null ? "0" : order.getAmount().toPlainString());
            p.setProperty("channel", nz(order.getChannel()));
            p.setProperty("status", order.getStatus() == null ? "PENDING" : order.getStatus().name());
            p.setProperty("createdAt", String.valueOf(order.getCreatedAt()));
            p.setProperty("paidAt", String.valueOf(order.getPaidAt()));
            p.setProperty("payerId", nz(order.getPayerId()));
            p.setProperty("channelOrderNo", nz(order.getChannelOrderNo()));
            p.setProperty("payUrl", nz(order.getPayUrl()));
            p.setProperty("note", nz(order.getNote()));
            File f = fileOf(order.getOrderNo());
            OutputStream os = null;
            try {
                os = new FileOutputStream(f);
                p.store(os, "SOYSPay order " + order.getOrderNo());
            } catch (IOException e) {
                e.printStackTrace();
            } finally {
                if (os != null) {
                    try {
                        os.close();
                    } catch (IOException ignored) {
                        // no-op
                    }
                }
            }
        }
    }

    private PayOrder readFromFile(File f) {
        Properties p = new Properties();
        InputStream is = null;
        try {
            is = new FileInputStream(f);
            p.load(is);
        } catch (IOException e) {
            return null;
        } finally {
            if (is != null) {
                try {
                    is.close();
                } catch (IOException ignored) {
                    // no-op
                }
            }
        }
        PayOrder o = new PayOrder();
        o.setOrderNo(p.getProperty("orderNo"));
        o.setPayee(p.getProperty("payee"));
        o.setIntermediary(p.getProperty("intermediary"));
        String amt = p.getProperty("amount", "0");
        try {
            o.setAmount(new BigDecimal(amt));
        } catch (RuntimeException ex) {
            o.setAmount(BigDecimal.ZERO);
        }
        o.setChannel(p.getProperty("channel"));
        String st = p.getProperty("status", "PENDING");
        try {
            o.setStatus(PayOrder.Status.valueOf(st));
        } catch (RuntimeException ex) {
            o.setStatus(PayOrder.Status.PENDING);
        }
        o.setCreatedAt(parseLong(p.getProperty("createdAt"), 0L));
        o.setPaidAt(parseLong(p.getProperty("paidAt"), 0L));
        o.setPayerId(p.getProperty("payerId"));
        o.setChannelOrderNo(p.getProperty("channelOrderNo"));
        o.setPayUrl(p.getProperty("payUrl"));
        o.setNote(p.getProperty("note"));
        return o;
    }

    private File fileOf(String orderNo) {
        return new File(ordersDir, orderNo + ".properties");
    }

    /**
     * 生成交易码：{@code PAY-yyyyMMdd-XXXXXX}。
     *
     * <p>格式与客户侧 {@code shop.html} 的输入框 placeholder 完全一致，避免“提示一种格式、
     * 实际生成另一种”的误导。后缀取 SecureRandom + 31 字符表（无 0/1/I/L/O），
     * 单日约 8.9 亿组合；仍保留缓存查重，极小概率碰撞时重试。</p>
     *
     * <p>存量订单（旧 {@code SP...} 格式）不受影响：本类只把交易码当字符串键使用，
     * 不解析格式、不拼路径，读出与查询照旧。</p>
     */
    private String genOrderNo() {
        String s;
        do {
            StringBuilder sb = new StringBuilder(ORDER_NO_PREFIX)
                    .append(LocalDate.now().format(ORDER_NO_DATE))
                    .append('-');
            for (int i = 0; i < ORDER_NO_SUFFIX_LEN; i++) {
                sb.append(ORDER_NO_ALPHABET[ORDER_NO_RANDOM.nextInt(ORDER_NO_ALPHABET.length)]);
            }
            s = sb.toString();
        } while (cache.containsKey(s));
        return s;
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    /** 维护渠道单号索引（渠道单号非空时）。 */
    private void indexChannelOrder(PayOrder o) {
        if (o == null || o.getChannelOrderNo() == null || o.getChannelOrderNo().trim().isEmpty()) {
            return;
        }
        if (o.getOrderNo() != null) {
            channelIndex.put(o.getChannelOrderNo().trim(), o.getOrderNo());
        }
    }

    private static long parseLong(String s, long def) {
        if (s == null) {
            return def;
        }
        try {
            return Long.parseLong(s);
        } catch (RuntimeException ex) {
            return def;
        }
    }
}
