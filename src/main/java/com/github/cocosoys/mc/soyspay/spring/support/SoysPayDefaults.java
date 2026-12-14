package com.github.cocosoys.mc.soyspay.spring.support;

import org.bukkit.plugin.Plugin;

/**
 * 插件内置兜底值：全工程<b>唯一</b>允许出现「代码默认值」的地方。
 *
 * <p>业务参数的事实源一律是 {@code config.yml}；这里的常量只在配置缺键/非法时兜底，
 * 避免「配置里一个值、代码里再抄一份默认值」的双源漂移（历史上 600 秒被抄了 6 处，
 * 改配置后 Mock 渠道仍返回 600，收银台倒计时与实际过期时间不一致）。</p>
 *
 * <p>新增业务默认值时必须加在这里，不得散落在 store/channel/service 中。</p>
 */
public final class SoysPayDefaults {

    /** 订单有效期（秒）：仅在 config.yml 的 {@code order.expire-seconds} 缺失/非法时使用。 */
    public static final long ORDER_EXPIRE_SECONDS = 600L;

    private SoysPayDefaults() {
    }

    /**
     * 读取订单有效期（秒）：{@code config.yml} 为唯一事实源，缺键或非正数时回退内置兜底值。
     *
     * <p>插件重载配置、保存渠道配置、下单响应下发有效期都必须经此方法，
     * 不得各写一份 {@code getLong("order.expire-seconds", 600)}。</p>
     *
     * @param owner 插件实例（null 直接返回兜底值）
     * @return 有效期秒数，恒大于 0
     */
    public static long orderExpireSeconds(Plugin owner) {
        if (owner == null) {
            return ORDER_EXPIRE_SECONDS;
        }
        long v = owner.getConfig().getLong("order.expire-seconds", ORDER_EXPIRE_SECONDS);
        return v > 0 ? v : ORDER_EXPIRE_SECONDS;
    }
}
