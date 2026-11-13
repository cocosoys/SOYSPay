package com.github.cocosoys.mc.soyspay.channel;

import java.math.BigDecimal;

/**
 * 统一支付通知：渠道回调经 {@link ChannelAdapter#parseNotify(Map)} 解析后的规范化结果，
 * 订单状态机据此推进到 {@code PAID}。
 */
public class PayNotify {

    /** 渠道侧订单号（与预下单回写一致，用于对账）。 */
    private String channelOrderNo;
    /** 是否支付成功。 */
    private boolean paid;
    /** 实付金额（元）。 */
    private BigDecimal paidAmount;
    /** 付款方标识（渠道回写，用于记录/对账）。 */
    private String payerId;
    /** 原始回调体（留档）。 */
    private String raw;

    public String getChannelOrderNo() {
        return channelOrderNo;
    }

    public void setChannelOrderNo(String channelOrderNo) {
        this.channelOrderNo = channelOrderNo;
    }

    public boolean isPaid() {
        return paid;
    }

    public void setPaid(boolean paid) {
        this.paid = paid;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public void setPaidAmount(BigDecimal paidAmount) {
        this.paidAmount = paidAmount;
    }

    public String getPayerId() {
        return payerId;
    }

    public void setPayerId(String payerId) {
        this.payerId = payerId;
    }

    public String getRaw() {
        return raw;
    }

    public void setRaw(String raw) {
        this.raw = raw;
    }
}
