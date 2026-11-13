package com.github.cocosoys.mc.soyspay.spring.entity;

/**
 * 下单请求体：由操作员页面（或外部系统）POST 提交。
 *
 * <p>交易额以字符串传入（前端输入框天然为文本），后端在 Service 层做
 * {@link java.math.BigDecimal} 解析与范围校验，避免 JSON 数字精度/格式歧义。</p>
 */
public class OrderCreateRequest {

    /** 收款方。 */
    private String payee;
    /** 中间交易所账户（聚合服务商子商户结算标识）。 */
    private String intermediary;
    /** 交易额（元，字符串）。 */
    private String amount;
    /** 支付渠道标识，可空（默认走 MockAdapter）。 */
    private String channel;
    /** 备注。 */
    private String note;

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

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
