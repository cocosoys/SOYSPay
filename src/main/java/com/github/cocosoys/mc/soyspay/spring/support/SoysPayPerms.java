package com.github.cocosoys.mc.soyspay.spring.support;

/**
 * 权限节点常量（唯一事实源的 Java 侧副本）。
 *
 * <p><b>同步要求</b>：Bukkit 的 {@code plugin.yml} 不读 Java 常量，权限节点必须在
 * {@code plugin.yml} 再声明一份。修改本类任一常量时，必须同步修改
 * {@code src/main/resources/plugin.yml} 的 {@code permissions} 段，否则会出现
 * 「端点校验通过、但权限从未在服务端注册」的静默不一致。</p>
 *
 * <p>引用方：{@code @ApiPermission} 注解（控制器）、{@code SoysPayErpExpansion}
 * 的 {@code permission()/perms()}。前端 {@code v-hasPermi} 仍需手写（跨语言无法共享常量）。</p>
 */
public final class SoysPayPerms {

    /** 创建收款订单（操作员下单）。 */
    public static final String ORDER_CREATE = "soyspay.order.create";
    /** 收款订单分页查询（ERP 管理面）。 */
    public static final String ORDER_LIST = "soyspay.order.list";
    /** 收款订单详情查看。 */
    public static final String ORDER_QUERY = "soyspay.order.query";
    /** 关闭待支付订单。 */
    public static final String ORDER_CLOSE = "soyspay.order.close";
    /** 向渠道主动查单同步状态。 */
    public static final String ORDER_SYNC = "soyspay.order.sync";
    /** 支付渠道配置清单。 */
    public static final String CHANNEL_LIST = "soyspay.channel.list";
    /** 修改支付渠道配置。 */
    public static final String CHANNEL_EDIT = "soyspay.channel.edit";
    /** 配置文件清单。 */
    public static final String ERP_CONFIG_LIST = "soyspay.erp.config.list";
    /** 读取插件配置文件。 */
    public static final String ERP_CONFIG_QUERY = "soyspay.erp.config.query";
    /** 修改插件配置文件。 */
    public static final String ERP_CONFIG_EDIT = "soyspay.erp.config.edit";

    private SoysPayPerms() {
    }
}
