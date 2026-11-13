package com.github.cocosoys.mc.soyspay.spring.entity.po;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 收款订单持久化对象（PO）：贯穿"下单 → 生成交易码 → 收银台 → 支付 → 状态机确认"全链路，
 * 也是 {@code plugins/SOYSPay/orders/<交易码>.properties} 的逐字段落盘形态。
 *
 * <p>状态机：{@code PENDING}(待支付) → {@code PAID}(已支付)；
 * 失败/超时侧态 {@code EXPIRED}(已过期) / {@code CLOSED}(已关闭) 预留（本版 Mock 不触发）。</p>
 *
 * <p><b>层职责</b>：本类只表达"存储里有什么"，不承担对外契约。对外输出一律经
 * {@link com.github.cocosoys.mc.soyspay.spring.entity.vo.PayOrderVo}（由
 * {@code spring.support.PayVoAssembler} 装配），禁止以 Map 拼装临时返回体。</p>
 */
public class PayOrder implements Serializable {

    /** 订单状态机。 */
    public enum Status {
        /** 已下单，等待付款。 */
        PENDING,
        /** 已收到渠道支付成功回调。 */
        PAID,
        /** 超过有效期未支付（预留）。 */
        EXPIRED,
        /** 被主动关闭（预留）。 */
        CLOSED
    }

    private String orderNo;       // 交易码（本插件生成，全局唯一）
    private String payee;         // 收款方
    private String intermediary;  // 中间交易所账户（聚合服务商子商户结算标识）
    private BigDecimal amount;    // 交易额（元）
    private String channel;       // 支付渠道标识（mock / 真实聚合商标识）
    private Status status = Status.PENDING;
    private long createdAt;       // 下单时间戳（ms）
    private long paidAt;          // 支付成功时间戳（ms）
    private String payerId;       // 付款方标识（渠道回调回写）
    private String channelOrderNo; // 渠道侧订单号（预下单回写）
    private String payUrl;        // 收款二维码内容（支付链接，收银台展示/编码）
    private String note;          // 备注

    public String getOrderNo() {
        return orderNo;
    }

    public void setOrderNo(String orderNo) {
        this.orderNo = orderNo;
    }

    public String getPayee() {
        return payee;
    }

    public void setPayee(String payee) {
        this.payee = payee;
    }

    public String getIntermediary() {
        return intermediary;
    }

    public void setIntermediary(String intermediary) {
        this.intermediary = intermediary;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public long getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(long paidAt) {
        this.paidAt = paidAt;
    }

    public String getPayerId() {
        return payerId;
    }

    public void setPayerId(String payerId) {
        this.payerId = payerId;
    }

    public String getChannelOrderNo() {
        return channelOrderNo;
    }

    public void setChannelOrderNo(String channelOrderNo) {
        this.channelOrderNo = channelOrderNo;
    }

    public String getPayUrl() {
        return payUrl;
    }

    public void setPayUrl(String payUrl) {
        this.payUrl = payUrl;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
