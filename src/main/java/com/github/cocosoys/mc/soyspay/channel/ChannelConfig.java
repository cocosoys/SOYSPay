package com.github.cocosoys.mc.soyspay.channel;

import org.bukkit.configuration.ConfigurationSection;

/**
 * 单个支付渠道的配置视图（由 {@code config.yml} 的 {@code channels.<id>} 段映射）。
 *
 * <p>通道标识取配置键名（如 {@code mock} / {@code shouqianba}），
 * {@link #getType()} 决定由哪个 {@link ChannelManager.ChannelFactory} 创建适配器，
 * 未写 type 时与标识一致。</p>
 */
public final class ChannelConfig {

    /** 渠道标识（配置键名，同时是下单请求的 channel 值）。 */
    private String id;
    /** 适配器类型（对应已注册的工厂）。 */
    private String type;
    /** 显示名（渠道清单展示用）。 */
    private String name;
    /** 是否启用。 */
    private boolean enabled;
    /** 聚合商商户号。 */
    private String merchantNo;
    /** 聚合商应用密钥（签名用）。 */
    private String appKey;
    /** 聚合商预下单接口地址。 */
    private String prepayUrl;

    /** 从配置段解析；段为 null 时返回默认（未启用）。 */
    public static ChannelConfig from(String id, ConfigurationSection sec) {
        ChannelConfig c = new ChannelConfig();
        c.id = id == null ? "" : id.trim().toLowerCase();
        if (sec == null) {
            c.type = c.id;
            c.name = c.id;
            c.enabled = false;
            return c;
        }
        c.type = trim(sec.getString("type", c.id));
        c.name = trim(sec.getString("name", c.id));
        c.enabled = sec.getBoolean("enabled", true);
        c.merchantNo = trim(sec.getString("merchant-no", ""));
        c.appKey = trim(sec.getString("app-key", ""));
        c.prepayUrl = trim(sec.getString("prepay-url", ""));
        return c;
    }

    private static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    public String getId() {
        return id;
    }

    public String getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getMerchantNo() {
        return merchantNo;
    }

    public String getAppKey() {
        return appKey;
    }

    public String getPrepayUrl() {
        return prepayUrl;
    }
}
