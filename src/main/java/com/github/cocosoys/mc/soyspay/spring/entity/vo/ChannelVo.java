package com.github.cocosoys.mc.soyspay.spring.entity.vo;

/**
 * 支付渠道视图对象（VO）：{@code GET /channels} 的输出形态。
 *
 * <p>{@code mock} 保持 "true"/"false" 字符串，与旧版 Map 返回体的 JSON 契约一致。</p>
 */
public class ChannelVo {

    /** 渠道标识（如 mock / shouqianba）。 */
    private final String channel;
    /** 渠道显示名。 */
    private final String name;
    /** 是否模拟渠道（"true"/"false"）。 */
    private final String mock;

    public ChannelVo(String channel, String name, boolean mock) {
        this.channel = channel;
        this.name = name;
        this.mock = String.valueOf(mock);
    }

    public String getChannel() {
        return channel;
    }

    public String getName() {
        return name;
    }

    public String getMock() {
        return mock;
    }
}
