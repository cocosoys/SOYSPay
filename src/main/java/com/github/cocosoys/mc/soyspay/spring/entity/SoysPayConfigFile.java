package com.github.cocosoys.mc.soyspay.spring.entity;

/**
 * 可编辑配置文件「事实源」：菜单 / 端点 / 文件读写全由它派生（数据驱动）。
 *
 * <p>当前仅覆盖 {@code config.yml}。注意 {@code channels} 段同时由专门的
 * {@code ChannelConfigWriter}（{@code PUT /erp/channel/{id}}）维护，但本枚举允许
 * 通用编辑器也读写整份文件——通过 {@code ConfigYamlWriter} 的行级保留注释合并，
 * 不会覆盖掉 {@code ChannelConfigWriter} 写出的注释与结构。</p>
 *
 * <p>数据目录 = {@code plugins/SOYSPay/}；保存后由 {@code SoysPayExpansion.reloadConfig()}
 * 热重载生效。</p>
 */
public enum SoysPayConfigFile {

    CONFIG("config", "核心配置", "config.yml", "回调地址、订单有效期、支付渠道等通用配置");

    private final String id;
    private final String name;
    private final String file;
    private final String desc;

    SoysPayConfigFile(String id, String name, String file, String desc) {
        this.id = id;
        this.name = name;
        this.file = file;
        this.desc = desc;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getFile() {
        return file;
    }

    public String getDesc() {
        return desc;
    }

    public static SoysPayConfigFile byId(String id) {
        if (id == null) {
            return null;
        }
        for (SoysPayConfigFile f : values()) {
            if (f.id.equals(id)) {
                return f;
            }
        }
        return null;
    }
}
