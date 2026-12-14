package com.github.cocosoys.mc.soyspay.channel;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * 预下单结果：渠道返回的"可支付"信息。
 *
 * <ul>
 *   <li>{@code payUrl}：收款二维码内容（通常是一个支付页 URL，真实聚合商会返回其收银台链接）。</li>
 *   <li>{@code channelOrderNo}：渠道侧订单号，用于后续对账/查询。</li>
 *   <li>{@code expireSeconds}：订单有效期（秒），超时未付应置为 EXPIRED。</li>
 *   <li>{@code extra}：渠道特有扩展字段（如跳转表单 HTML、raw 报文等）。</li>
 * </ul>
 */
public class PrepayResult {

    private String payUrl;
    private String channelOrderNo;
    private int expireSeconds;
    private Map<String, String> extra = new HashMap<String, String>();

    public String getPayUrl() {
        return payUrl;
    }

    public void setPayUrl(String payUrl) {
        this.payUrl = payUrl;
    }

    public String getChannelOrderNo() {
        return channelOrderNo;
    }

    public void setChannelOrderNo(String channelOrderNo) {
        this.channelOrderNo = channelOrderNo;
    }

    public int getExpireSeconds() {
        return expireSeconds;
    }

    public void setExpireSeconds(int expireSeconds) {
        this.expireSeconds = expireSeconds;
    }

    public Map<String, String> getExtra() {
        return extra == null ? Collections.<String, String>emptyMap() : extra;
    }

    public void setExtra(Map<String, String> extra) {
        this.extra = extra;
    }

    /**
     * 便捷构造。
     *
     * <p>有效期字段不设默认值（保持 0）：订单有效期唯一来源是 config.yml，
     * 由 {@code PayOrderServiceImpl} 在预下单后统一注入
     * {@code orderStore.getExpireSeconds()}，避免渠道适配器各写一份 600。</p>
     */
    public static PrepayResult of(String payUrl, String channelOrderNo) {
        PrepayResult r = new PrepayResult();
        r.payUrl = payUrl;
        r.channelOrderNo = channelOrderNo;
        return r;
    }
}
