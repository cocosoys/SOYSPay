package com.github.cocosoys.mc.soyspay.spring.entity.vo;

import com.github.cocosoys.mc.soyspay.channel.ChannelConfig;

/**
 * 渠道配置 VO（ERP 管理面 /erp/channel/list 输出）。
 *
 * <p>appKey 脱敏：列表只回末 4 位，编辑时留空表示「不修改」。</p>
 */
public class ChannelConfigVo {

    private String id;
    private String type;
    private String name;
    private boolean enabled;
    private String merchantNo;
    /** 脱敏：空值或短于 4 位时全遮。 */
    private String appKeyMasked;
    private String prepayUrl;

    public static ChannelConfigVo from(ChannelConfig cfg) {
        ChannelConfigVo v = new ChannelConfigVo();
        if (cfg == null) {
            return v;
        }
        v.id = cfg.getId();
        v.type = cfg.getType();
        v.name = cfg.getName();
        v.enabled = cfg.isEnabled();
        v.merchantNo = cfg.getMerchantNo();
        v.appKeyMasked = maskKey(cfg.getAppKey());
        v.prepayUrl = cfg.getPrepayUrl();
        return v;
    }

    private static String maskKey(String key) {
        if (key == null || key.isEmpty()) {
            return "";
        }
        int n = key.length();
        if (n <= 4) {
            return "****";
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n - 4; i++) {
            sb.append('*');
        }
        sb.append(key.substring(n - 4));
        return sb.toString();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getMerchantNo() {
        return merchantNo;
    }

    public void setMerchantNo(String merchantNo) {
        this.merchantNo = merchantNo;
    }

    public String getAppKeyMasked() {
        return appKeyMasked;
    }

    public void setAppKeyMasked(String appKeyMasked) {
        this.appKeyMasked = appKeyMasked;
    }

    public String getPrepayUrl() {
        return prepayUrl;
    }

    public void setPrepayUrl(String prepayUrl) {
        this.prepayUrl = prepayUrl;
    }
}
