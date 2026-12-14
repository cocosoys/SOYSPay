package com.github.cocosoys.mc.soyspay.spring.entity.vo;

/**
 * 收款订单视图对象（VO）：订单对前端/调用方输出的唯一形态。
 *
 * <p>本类为纯数据载体，不持有转换逻辑：PO → VO 的映射统一由
 * {@link com.github.cocosoys.mc.soyspay.spring.support.PayVoAssembler} 负责，
 * 替代旧版 {@code PayOrder.toMap()} 的 Map 拼装写法；
 * {@code cashierUrl} 仅在下单响应中由 Service 层填充。</p>
 */
public class PayOrderVo {

    /** 交易码（本插件生成，全局唯一）。 */
    private String orderNo;
    /** 收款方。 */
    private String payee;
    /** 中间交易所账户（聚合服务商子商户结算标识）。 */
    private String intermediary;
    /** 交易额（元，plain 字符串，避免科学计数法）。 */
    private String amount;
    /** 支付渠道标识。 */
    private String channel;
    /** 订单状态（PENDING/PAID/EXPIRED/CLOSED）。 */
    private String status;
    /** 下单时间戳（ms）。 */
    private long createdAt;
    /**
     * 订单有效期（秒）：由后端按 config.yml 的 {@code order.expire-seconds} 下发，
     * 客户端据此渲染倒计时/进度条，不再各自写死 600。
     */
    private int expireSeconds;
    /** 支付成功时间戳（ms）。 */
    private long paidAt;
    /** 付款方标识（渠道回调回写）。 */
    private String payerId;
    /** 渠道侧订单号。 */
    private String channelOrderNo;
    /** 收款二维码内容（支付链接）。 */
    private String payUrl;
    /** 备注。 */
    private String note;
    /** 收银台链接（仅下单响应填充）。 */
    private String cashierUrl;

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

    public String getAmount() {
        return amount;
    }

    public void setAmount(String amount) {
        this.amount = amount;
    }

    public String getChannel() {
        return channel;
    }

    public void setChannel(String channel) {
        this.channel = channel;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public long getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    public int getExpireSeconds() {
        return expireSeconds;
    }

    public void setExpireSeconds(int expireSeconds) {
        this.expireSeconds = expireSeconds;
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

    public String getCashierUrl() {
        return cashierUrl;
    }

    public void setCashierUrl(String cashierUrl) {
        this.cashierUrl = cashierUrl;
    }
}
