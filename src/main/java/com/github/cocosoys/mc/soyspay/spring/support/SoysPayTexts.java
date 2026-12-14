package com.github.cocosoys.mc.soyspay.spring.support;

/**
 * 编译期文案常量：仅用于 {@code @ApiName} 注解值。
 *
 * <p><b>为什么不能 i18n</b>：Java 注解的属性值必须是编译期常量，无法从
 * {@code language/*.yml} 动态读取。因此本类只能承载中文原文（集中一份，便于统一修改），
 * 不会随 {@code soys.i18n.language} 切换语言——这是注解机制的硬约束，不是遗漏。</p>
 *
 * <p>运行时可翻译的提示语（{@code AjaxResult.error/success}、菜单名、渠道显示名）
 * 一律走 {@link com.github.cocosoys.mc.soyspay.i18n.SoysPayI18n}，不要放这里。</p>
 */
public final class SoysPayTexts {

    // ===== 客户侧端点 =====
    /** 创建收款订单。 */
    public static final String API_ORDER_CREATE = "创建收款订单";
    /** 查询订单状态。 */
    public static final String API_ORDER_QUERY = "查询订单状态";
    /** 模拟支付（Mock 渠道）。 */
    public static final String API_MOCK_PAY = "模拟支付（Mock 渠道）";
    /** 可用支付渠道。 */
    public static final String API_CHANNELS = "可用支付渠道";

    // ===== ERP 管理面端点 =====
    /** 收款订单分页查询。 */
    public static final String API_ERP_ORDER_LIST = "收款订单分页查询";
    /** 收款订单详情。 */
    public static final String API_ERP_ORDER_DETAIL = "收款订单详情";
    /** 关闭收款订单。 */
    public static final String API_ERP_ORDER_CLOSE = "关闭收款订单";
    /** 同步订单状态（向渠道查单）。 */
    public static final String API_ERP_ORDER_SYNC = "同步订单状态（向渠道查单）";
    /** 收款概览统计。 */
    public static final String API_ERP_ORDER_STAT = "收款概览统计";
    /** 支付渠道配置清单。 */
    public static final String API_ERP_CHANNEL_LIST = "支付渠道配置清单";
    /** 修改支付渠道配置。 */
    public static final String API_ERP_CHANNEL_EDIT = "修改支付渠道配置";

    // ===== 配置端点 =====
    /** 配置文件清单。 */
    public static final String API_CONFIG_FILES = "配置文件清单";
    /** 配置文件读取。 */
    public static final String API_CONFIG_LOAD = "配置文件读取";
    /** 配置文件保存。 */
    public static final String API_CONFIG_SAVE = "配置文件保存";

    // ===== 回调端点 =====
    /** 渠道异步回调。 */
    public static final String API_NOTIFY = "渠道异步回调";

    private SoysPayTexts() {
    }
}
