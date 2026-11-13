package com.github.cocosoys.mc.soyspay.spring.entity;

/**
 * 订单查询条件（ERP 管理面 /erp/order/list 的查询参数）。
 *
 * <p>所有条件可空；分页默认 {@code pageNum=1, pageSize=10}。
 * 时间区间用 {@code createdAtFrom} / {@code createdAtTo}（毫秒时间戳）。</p>
 */
public class ErpOrderQuery {

    /** 页码（从 1 起）。 */
    private int pageNum = 1;
    /** 每页条数（默认 10）。 */
    private int pageSize = 10;
    /** 交易码（精确匹配）。 */
    private String orderNo;
    /** 收款方（模糊匹配）。 */
    private String payee;
    /** 中间账户（模糊匹配）。 */
    private String intermediary;
    /** 渠道标识（精确匹配）。 */
    private String channel;
    /** 订单状态（精确匹配）。 */
    private String status;
    /** 创建起始时间（ms，包含）。 */
    private Long createdAtFrom;
    /** 创建结束时间（ms，包含）。 */
    private Long createdAtTo;

    public int getPageNum() {
        return pageNum;
    }

    public void setPageNum(int pageNum) {
        this.pageNum = pageNum <= 0 ? 1 : pageNum;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize <= 0 ? 10 : Math.min(pageSize, 200);
    }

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

    public Long getCreatedAtFrom() {
        return createdAtFrom;
    }

    public void setCreatedAtFrom(Long createdAtFrom) {
        this.createdAtFrom = createdAtFrom;
    }

    public Long getCreatedAtTo() {
        return createdAtTo;
    }

    public void setCreatedAtTo(Long createdAtTo) {
        this.createdAtTo = createdAtTo;
    }
}
