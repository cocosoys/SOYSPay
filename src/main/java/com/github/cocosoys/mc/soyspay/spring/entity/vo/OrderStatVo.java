package com.github.cocosoys.mc.soyspay.spring.entity.vo;

import java.math.BigDecimal;

/**
 * 订单概览 VO（ERP 管理面 /erp/order/stat 的输出）。
 */
public class OrderStatVo {

    /** 今日创建订单数。 */
    private long todayCount;
    /** 今日创建订单的金额合计（元）。 */
    private BigDecimal todayAmount;
    /** 今日已支付订单数。 */
    private long todayPaidCount;
    /** 今日已支付金额合计（元）。 */
    private BigDecimal todayPaidAmount;
    /** 今日成功率 = todayPaidCount / todayCount（0/0 → 0）。 */
    private double todaySuccessRate;
    /** 全系统待支付订单数。 */
    private long pendingCount;
    /** 全系统订单总数。 */
    private long totalCount;
    /** 全系统已支付金额合计（元）。 */
    private BigDecimal totalPaidAmount;

    public long getTodayCount() {
        return todayCount;
    }

    public void setTodayCount(long todayCount) {
        this.todayCount = todayCount;
    }

    public BigDecimal getTodayAmount() {
        return todayAmount;
    }

    public void setTodayAmount(BigDecimal todayAmount) {
        this.todayAmount = todayAmount;
    }

    public long getTodayPaidCount() {
        return todayPaidCount;
    }

    public void setTodayPaidCount(long todayPaidCount) {
        this.todayPaidCount = todayPaidCount;
    }

    public BigDecimal getTodayPaidAmount() {
        return todayPaidAmount;
    }

    public void setTodayPaidAmount(BigDecimal todayPaidAmount) {
        this.todayPaidAmount = todayPaidAmount;
    }

    public double getTodaySuccessRate() {
        return todaySuccessRate;
    }

    public void setTodaySuccessRate(double todaySuccessRate) {
        this.todaySuccessRate = todaySuccessRate;
    }

    public long getPendingCount() {
        return pendingCount;
    }

    public void setPendingCount(long pendingCount) {
        this.pendingCount = pendingCount;
    }

    public long getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(long totalCount) {
        this.totalCount = totalCount;
    }

    public BigDecimal getTotalPaidAmount() {
        return totalPaidAmount;
    }

    public void setTotalPaidAmount(BigDecimal totalPaidAmount) {
        this.totalPaidAmount = totalPaidAmount;
    }
}
