package com.github.cocosoys.mc.soyspay;

import com.github.cocosoys.mc.soyshttpovermc.api.SoysExpansion;
import com.github.cocosoys.mc.soyshttpovermc.api.SoysHttpOverMcApi;
import com.github.cocosoys.mc.soyspay.channel.ChannelContext;
import com.github.cocosoys.mc.soyspay.channel.ChannelManager;
import com.github.cocosoys.mc.soyspay.i18n.SoysPayI18n;
import com.github.cocosoys.mc.soyspay.spring.controller.SoysPayAdminController;
import com.github.cocosoys.mc.soyspay.spring.controller.SoysPayController;
import com.github.cocosoys.mc.soyspay.spring.controller.SoysPayNotifyController;
import com.github.cocosoys.mc.soyspay.spring.controller.SoysPayConfigController;
import com.github.cocosoys.mc.soyspay.spring.impl.ErpOrderServiceImpl;
import com.github.cocosoys.mc.soyspay.spring.impl.PayOrderServiceImpl;
import com.github.cocosoys.mc.soyspay.spring.impl.SoysPayConfigServiceImpl;
import com.github.cocosoys.mc.soyspay.spring.service.ErpOrderService;
import com.github.cocosoys.mc.soyspay.spring.service.PayOrderService;
import com.github.cocosoys.mc.soyspay.spring.support.SoysPayDefaults;
import com.github.cocosoys.mc.soyspay.store.OrderStore;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.List;

/**
 * SOYSPay 的 SOYSHTTPOverMC 扩展定义。
 *
 * <p>继承 {@link SoysExpansion}：在 {@code SOYSPay#onEnable()} 中经 {@code register()} 注册后，
 * 框架自动完成端点注册、页面托管（{@code dist/} → {@code /web/plugins/SOYSPay}）、CORS 与卸载。</p>
 *
 * <p>分层装配：{@code store/channel}（基础设施）→ {@code spring.impl.PayOrderServiceImpl}
 * （业务实现）→ {@code spring.controller.SoysPayController}（注解映射与委托），
 * 控制器与页面资源由 {@link #buildControllers()} 与 {@link #resourceRoot()} 注册。</p>
 */
public final class SoysPayExpansion extends SoysExpansion {

    /** 订单存储（磁盘 + 内存缓存，基础设施层）。 */
    private final OrderStore orderStore = new OrderStore();
    /** 支付渠道注册表（默认含 Mock 渠道，基础设施层）。 */
    private final ChannelManager channelManager = new ChannelManager();
    /** 收款订单服务（业务实现层）。 */
    private final PayOrderService payOrderService = new PayOrderServiceImpl(orderStore, channelManager);
    /** ERP 管理面服务（业务实现层，订单查询/关单/统计/渠道配置）。 */
    private final ErpOrderService erpOrderService = new ErpOrderServiceImpl(orderStore, channelManager);
    /** 业务端点控制器（注解映射与委托）。 */
    private final SoysPayController controller = new SoysPayController(payOrderService);
    /** ERP 管理面端点控制器（注解映射与委托）。 */
    private final SoysPayAdminController adminController = new SoysPayAdminController(erpOrderService);
    /** 渠道回调控制器（匿名入口，验签在适配器内）。 */
    private final SoysPayNotifyController notifyController = new SoysPayNotifyController(payOrderService);

    /** 模块唯一标识，同时用于页面 tag 与卸载。 */
    @Override
    public String getIdentifier() {
        return "soyspay";
    }

    @Override
    public String getAuthor() {
        return "cocosoys";
    }

    @Override
    public String getVersion() {
        return "1.0-SNAPSHOT";
    }

    /** 前端资源根：自动托管 jar 内 {@code dist/}（或磁盘 {@code plugins/SOYSPay/dist/}），前缀 /web/plugins/SOYSPay。 */
    @Override
    protected String resourceRoot() {
        return "dist";
    }

    /**
     * 扩展声明页（SOYSHTTPOverMC 1.5.2+）：向框架自声明本插件可打开的页面，
     * 供管理命令 {@code /soyshttp pages}（默认视图只列声明页）检索展示。
     *
     * <p>客户侧两页是 {@code dist/} 下的物理文件，由父类 {@code registerPages()} 在
     * 目录托管与 SPA 回退声明之后回调本钩子；owner 与 {@code expansion:soyspay}
     * tag 由父类 {@code declarePage(route, description)} 自动附带，卸载由父类
     * {@code unregisterPages()} 按 tag 统一清理，本类无需写注销逻辑。</p>
     *
     * <p>声明页只负责“列出可打开页面”，不参与内容伺服/缓存/权限判定，也不改变
     * 实际访问路径（真实可访问仍由 dist 物理登记 + SPA 回退决定）。</p>
     *
     * <p><b>ERP 命名空间说明</b>：{@code /web/plugins/SOYSPay-ERP} 是代理托管
     * （proxy=true）的自定义命名空间，不在本插件 owner 命名空间
     * {@code /web/plugins/SOYSPay} 之内；框架 {@code WebRegistry.declarePage()}
     * 对以 {@code /web/plugins/} 开头且不落在本 owner 命名空间的 route 会按
     * “越界命名空间”拒绝（返回 null + warn），因此 ERP 的 SPA 路由暂无法在此申报，
     * 见 {@code SoysPayErpExpansion#registerPages()} 的注释。</p>
     */
    @Override
    protected void registerDeclaredPages() {
        declarePage("/index.html", SoysPayI18n.t("soyspay.page.shop-entry", "客户侧客户入口（输入交易码）"));
        declarePage("/pay.html", SoysPayI18n.t("soyspay.page.pay", "客户侧扫码收银台（?order=交易码）"));
    }

    /**
     * 待注册的端点实例：业务控制器（自动挂 {@code /api/plugins/SOYSPay} 前缀，
     * 前缀取 plugin.yml 插件名，注意大小写）。
     */
    @Override
    protected List<Object> buildControllers() {
        return Arrays.asList(this, controller, adminController, notifyController,
                new SoysPayConfigController(new SoysPayConfigServiceImpl(this)));
    }

    /**
     * 注册回调：装载配置并应用到运行时。
     * 真实聚合商在此追加一行工厂注册：
     * {@code channelManager.registerFactory("shouqianba", (cfg, ctx) -> new ShouqianbaAdapter(cfg, ctx));}
     */
    @Override
    public boolean onRegister() {
        reloadConfig();
        return true;
    }

    /**
     * 重新装载 config.yml 并应用到运行时：先把磁盘改动刷入内存（Spigot 默认不自动重读），
     * 再注入 notify 回调基础地址、重装渠道、刷新订单有效期。
     *
     * <p>供 {@link #onRegister()} 与配置文件保存后的热重载调用。配置菜单保存整份文件后，
     * 经此方法让 notify 地址 / 订单有效期 / 渠道立即生效（插件级开关仍建议重启）。</p>
     */
    public void reloadConfig() {
        Plugin owner = getOwner();
        SoysHttpOverMcApi api = getApi();
        if (owner == null || api == null) {
            return;
        }
        // 先把磁盘上的 config.yml 改动刷回内存（JavaPlugin.reloadConfig 重读 dataFolder 下的 config.yml）
        if (owner instanceof JavaPlugin) {
            ((JavaPlugin) owner).reloadConfig();
        }
        String publicBase = owner.getConfig().getString("notify.public-base-url", "");
        ChannelContext ctx = new ChannelContext(api.getHttpClient(), api.getToolkit(),
                owner.getName(), publicBase);
        channelManager.reload(owner.getConfig(), ctx);
        // 订单有效期：唯一事实源 config.yml（缺键/非法时才用 SoysPayDefaults 兜底）
        orderStore.setExpireSeconds(SoysPayDefaults.orderExpireSeconds(owner));
    }

    /**
     * 跨域声明：来源由 {@code config.yml} 的 {@code cors.allow-origin} 控制。
     *
     * <p><b>留空 = 仅同源</b>：返回空数组（不登记任何 CORS 声明，响应不写
     * {@code Access-Control-Allow-Origin} 头）。<b>不能</b>把空串传给 CorsSpec——
     * 框架 {@code CorsRegistry.register()} 会把空 origin 回退成 {@code *}（全放开），
     * 与“仅同源”语义正好相反。</p>
     *
     * <p>注意：CORS 在扩展注册阶段登记一次，修改配置后需<b>重启服务器</b>生效，
     * {@code /soyshttp reload} 不会重新登记 CORS。</p>
     */
    @Override
    protected CorsSpec[] cors() {
        Plugin owner = getOwner();
        if (owner == null) {
            return new CorsSpec[0];
        }
        String origin = owner.getConfig().getString("cors.allow-origin", "");
        if (origin == null || origin.trim().isEmpty()) {
            return new CorsSpec[0];
        }
        String prefix = apiPrefix();
        if (prefix.isEmpty()) {
            // 前缀推导失败时宁可不登记 CORS，也不能退化成全局 "/"（会覆盖其它插件路径）
            return new CorsSpec[0];
        }
        return new CorsSpec[]{
                new CorsSpec(prefix, origin.trim(), "GET,POST,OPTIONS", "*", false)
        };
    }

    /**
     * 本插件注解式 API 前缀：优先由框架按插件名派生（{@code /api/plugins/<插件名>}），
     * 框架未就绪时才回退同名拼接，避免把插件名写死在 CORS 声明里。
     */
    private String apiPrefix() {
        Plugin owner = getOwner();
        if (owner == null) {
            return "";
        }
        SoysHttpOverMcApi api = getApi();
        if (api != null) {
            String prefix = api.getToolkit().apiFullPrefix(owner.getName());
            if (prefix != null && !prefix.isEmpty()) {
                return prefix;
            }
        }
        return "/api/plugins/" + owner.getName();
    }

    /** 便于其它扩展在运行时注册真实渠道（如收钱吧/拉卡拉/汇付）。 */
    public ChannelManager channelManager() {
        return channelManager;
    }

    /** 便于测试/运维直接访问订单存储。 */
    public OrderStore orderStore() {
        return orderStore;
    }

    /** ERP 管理面服务（供 SoysPayErpExpansion 组装控制器）。 */
    public ErpOrderService erpOrderService() {
        return erpOrderService;
    }
}
