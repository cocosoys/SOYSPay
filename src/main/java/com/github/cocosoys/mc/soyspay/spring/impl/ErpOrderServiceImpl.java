package com.github.cocosoys.mc.soyspay.spring.impl;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.util.TableDataInfo;
import com.github.cocosoys.mc.soyspay.channel.ChannelAdapter;
import com.github.cocosoys.mc.soyspay.channel.ChannelConfig;
import com.github.cocosoys.mc.soyspay.channel.ChannelConfigWriter;
import com.github.cocosoys.mc.soyspay.channel.ChannelManager;
import com.github.cocosoys.mc.soyspay.channel.PayNotify;
import com.github.cocosoys.mc.soyspay.i18n.SoysPayI18n;
import com.github.cocosoys.mc.soyspay.spring.entity.ErpOrderQuery;
import com.github.cocosoys.mc.soyspay.spring.entity.po.PayOrder;
import com.github.cocosoys.mc.soyspay.spring.entity.vo.ChannelConfigVo;
import com.github.cocosoys.mc.soyspay.spring.entity.vo.OrderStatVo;
import com.github.cocosoys.mc.soyspay.spring.entity.vo.PayOrderVo;
import com.github.cocosoys.mc.soyspay.spring.support.PayVoAssembler;
import com.github.cocosoys.mc.soyspay.spring.support.SoysPayDefaults;
import com.github.cocosoys.mc.soyspay.spring.service.ErpOrderService;
import com.github.cocosoys.mc.soyspay.store.OrderStore;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.File;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * ERP 管理面业务实现：订单查询/关单/统计/渠道配置。
 */
public class ErpOrderServiceImpl implements ErpOrderService {

    private final OrderStore orderStore;
    private final ChannelManager channelManager;

    public ErpOrderServiceImpl(OrderStore orderStore, ChannelManager channelManager) {
        this.orderStore = orderStore;
        this.channelManager = channelManager;
    }

    @Override
    public TableDataInfo listOrders(ErpOrderQuery query) {
        if (query == null) {
            query = new ErpOrderQuery();
        }
        List<PayOrder> all = orderStore.snapshot();
        long total = 0L;
        List<PayOrder> filtered = new ArrayList<PayOrder>();
        for (PayOrder o : all) {
            if (!match(o, query)) {
                continue;
            }
            total++;
            filtered.add(o);
        }
        // 按创建时间倒序
        Collections.sort(filtered, new Comparator<PayOrder>() {
            @Override
            public int compare(PayOrder a, PayOrder b) {
                return Long.compare(b.getCreatedAt(), a.getCreatedAt());
            }
        });
        int pageNum = query.getPageNum();
        int pageSize = query.getPageSize();
        int from = (pageNum - 1) * pageSize;
        int to = Math.min(from + pageSize, filtered.size());
        List<Object> rows = new ArrayList<Object>();
        if (from < to) {
            for (PayOrder o : filtered.subList(from, to)) {
                rows.add(PayVoAssembler.toVo(o, orderStore.getExpireSeconds()));
            }
        }
        return TableDataInfo.success(rows, total);
    }

    @Override
    public AjaxResult getOrder(String orderNo) {
        PayOrder o = orderStore.get(orderNo);
        if (o == null) {
            return AjaxResult.notFound(SoysPayI18n.t("soyspay.err.order-not-found", "订单不存在"));
        }
        return AjaxResult.success(PayVoAssembler.toVo(o, orderStore.getExpireSeconds()));
    }

    @Override
    public AjaxResult closeOrder(String orderNo) {
        if (orderNo == null || orderNo.trim().isEmpty()) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.order-no-empty", "交易码不能为空"));
        }
        PayOrder o = orderStore.get(orderNo.trim());
        if (o == null) {
            return AjaxResult.notFound(SoysPayI18n.t("soyspay.err.order-not-found", "订单不存在"));
        }
        if (o.getStatus() == PayOrder.Status.PAID) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.order-paid-cannot-close",
                    "订单已支付，无法关单"));
        }
        if (o.getStatus() == PayOrder.Status.CLOSED) {
            return AjaxResult.success(SoysPayI18n.t("soyspay.ok.order-already-closed",
                    "订单已是关闭状态"));
        }
        boolean ok = orderStore.close(orderNo.trim());
        return ok ? AjaxResult.success(SoysPayI18n.t("soyspay.ok.close-success", "关单成功"),
                        PayVoAssembler.toVo(orderStore.get(orderNo.trim()), orderStore.getExpireSeconds()))
                : AjaxResult.error(SoysPayI18n.t("soyspay.err.close-failed",
                        "关单失败：订单状态不可关闭"));
    }

    @Override
    public AjaxResult syncOrder(String orderNo) {
        PayOrder o = orderStore.get(orderNo);
        if (o == null) {
            return AjaxResult.notFound(SoysPayI18n.t("soyspay.err.order-not-found", "订单不存在"));
        }
        // 已是终态：PAID / CLOSED / EXPIRED 不查（无意义）
        if (o.getStatus() != PayOrder.Status.PENDING) {
            return AjaxResult.success(SoysPayI18n.t("soyspay.ok.order-terminal-skip",
                            "订单已是终态（{0}），无需同步", o.getStatus()),
                    PayVoAssembler.toVo(o, orderStore.getExpireSeconds()));
        }
        ChannelAdapter adapter = channelManager.find(o.getChannel());
        if (adapter == null) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.order-channel-missing",
                    "订单渠道未启用或不存在: {0}", o.getChannel()));
        }
        PayNotify notify = adapter.queryOrder(o);
        if (notify == null) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.channel-no-query",
                    "该渠道不支持主动查单: {0}", adapter.channel()));
        }
        if (!notify.isPaid()) {
            return AjaxResult.success(SoysPayI18n.t("soyspay.ok.channel-unpaid",
                            "渠道查询结果：未支付"),
                    PayVoAssembler.toVo(o, orderStore.getExpireSeconds()));
        }
        // 渠道确认已支付 → 幂等推进状态机
        if (!orderStore.markPaid(o.getOrderNo(), notify)) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.sync-failed", "同步失败：订单状态异常"));
        }
        return AjaxResult.success(SoysPayI18n.t("soyspay.ok.sync-success",
                        "同步成功（渠道确认已支付）"),
                PayVoAssembler.toVo(orderStore.get(o.getOrderNo()), orderStore.getExpireSeconds()));
    }

    @Override
    public AjaxResult stat() {
        List<PayOrder> all = orderStore.snapshot();
        OrderStatVo vo = new OrderStatVo();

        // 今日零点
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long todayStart = cal.getTimeInMillis();

        BigDecimal todayAmount = BigDecimal.ZERO;
        BigDecimal todayPaidAmount = BigDecimal.ZERO;
        BigDecimal totalPaidAmount = BigDecimal.ZERO;
        long todayCount = 0;
        long todayPaidCount = 0;
        long pendingCount = 0;

        for (PayOrder o : all) {
            long created = o.getCreatedAt();
            boolean today = created >= todayStart;
            if (today) {
                todayCount++;
                todayAmount = todayAmount.add(o.getAmount() == null ? BigDecimal.ZERO : o.getAmount());
            }
            if (o.getStatus() == PayOrder.Status.PAID) {
                if (today) {
                    todayPaidCount++;
                    todayPaidAmount = todayPaidAmount.add(o.getAmount() == null ? BigDecimal.ZERO : o.getAmount());
                }
                totalPaidAmount = totalPaidAmount.add(o.getAmount() == null ? BigDecimal.ZERO : o.getAmount());
            }
            if (o.getStatus() == PayOrder.Status.PENDING) {
                pendingCount++;
            }
        }

        vo.setTodayCount(todayCount);
        vo.setTodayAmount(todayAmount);
        vo.setTodayPaidCount(todayPaidCount);
        vo.setTodayPaidAmount(todayPaidAmount);
        vo.setTodaySuccessRate(todayCount > 0 ? (double) todayPaidCount / (double) todayCount : 0.0);
        vo.setPendingCount(pendingCount);
        vo.setTotalCount(all.size());
        vo.setTotalPaidAmount(totalPaidAmount);

        return AjaxResult.success(vo);
    }

    @Override
    public AjaxResult listChannels() {
        List<ChannelConfigVo> list = new ArrayList<ChannelConfigVo>();
        for (ChannelConfig cfg : channelManager.configs()) {
            list.add(ChannelConfigVo.from(cfg));
        }
        return AjaxResult.success(list);
    }

    @Override
    public AjaxResult updateChannel(String id, String merchantNo, String appKey, String prepayUrl,
                                    Boolean enabled, String name) {
        if (id == null || id.trim().isEmpty()) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.channel-id-empty", "渠道标识不能为空"));
        }
        // 渠道块不存在则拒绝（不自动创建新块，避免误写）
        boolean found = false;
        for (ChannelConfig c : channelManager.configs()) {
            if (id.equalsIgnoreCase(c.getId())) {
                found = true;
                break;
            }
        }
        if (!found) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.channel-not-found",
                    "渠道不存在: {0}", id));
        }

        JavaPlugin plugin = JavaPlugin.getProvidingPlugin(ErpOrderServiceImpl.class);
        File cfgFile = new File(plugin.getDataFolder(), "config.yml");
        int changed;
        try {
            changed = new ChannelConfigWriter(cfgFile).update(id, enabled, name,
                    merchantNo, appKey, prepayUrl);
        } catch (IOException e) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.config-write",
                    "配置写入失败: {0}", e.getMessage()));
        }
        if (changed == 0) {
            return AjaxResult.success(SoysPayI18n.t("soyspay.ok.no-change", "无变更"));
        }

        // 让 Bukkit 内存对象与磁盘对齐 → 重装渠道 → 同步订单有效期
        plugin.reloadConfig();
        channelManager.reload(plugin.getConfig(), channelManager.context());
        orderStore.setExpireSeconds(SoysPayDefaults.orderExpireSeconds(plugin));

        return AjaxResult.success(SoysPayI18n.t("soyspay.ok.channel-updated",
                "渠道配置已更新并热重载（{0} 项）", changed));
    }

    private static boolean match(PayOrder o, ErpOrderQuery q) {
        if (o == null) return false;
        if (q.getOrderNo() != null && !q.getOrderNo().trim().isEmpty()
                && !o.getOrderNo().equalsIgnoreCase(q.getOrderNo().trim())) {
            return false;
        }
        if (q.getPayee() != null && !q.getPayee().trim().isEmpty()
                && (o.getPayee() == null
                        || !o.getPayee().toLowerCase().contains(q.getPayee().trim().toLowerCase()))) {
            return false;
        }
        if (q.getIntermediary() != null && !q.getIntermediary().trim().isEmpty()
                && (o.getIntermediary() == null
                        || !o.getIntermediary().toLowerCase().contains(q.getIntermediary().trim().toLowerCase()))) {
            return false;
        }
        if (q.getChannel() != null && !q.getChannel().trim().isEmpty()
                && !q.getChannel().trim().equalsIgnoreCase(o.getChannel())) {
            return false;
        }
        if (q.getStatus() != null && !q.getStatus().trim().isEmpty()
                && (o.getStatus() == null
                        || !o.getStatus().name().equalsIgnoreCase(q.getStatus().trim()))) {
            return false;
        }
        if (q.getCreatedAtFrom() != null && o.getCreatedAt() < q.getCreatedAtFrom()) {
            return false;
        }
        if (q.getCreatedAtTo() != null && o.getCreatedAt() > q.getCreatedAtTo()) {
            return false;
        }
        return true;
    }
}
