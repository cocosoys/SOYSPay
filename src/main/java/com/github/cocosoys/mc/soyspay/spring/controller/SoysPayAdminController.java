package com.github.cocosoys.mc.soyspay.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPermission;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PathVariable;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PutMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestParam;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.util.TableDataInfo;
import com.github.cocosoys.mc.soyspay.spring.entity.ErpOrderQuery;
import com.github.cocosoys.mc.soyspay.spring.service.ErpOrderService;

/**
 * ERP 管理面端点（控制器层：只做注解映射与委托，业务实现在
 * {@link com.github.cocosoys.mc.soyspay.spring.impl.ErpOrderServiceImpl}）。
 *
 * <p>所有端点均需登录（{@code @ApiPermission}），权限节点命名空间 {@code soyspay.*}。</p>
 */
public class SoysPayAdminController {

    private final ErpOrderService erpOrderService;

    public SoysPayAdminController(ErpOrderService erpOrderService) {
        this.erpOrderService = erpOrderService;
    }

    @ApiName("收款订单分页查询")
    @ApiPermission("soyspay.order.list")
    @GetMapping("/erp/order/list")
    public TableDataInfo list(
            @RequestParam(name = "pageNum", required = false) Integer pageNum,
            @RequestParam(name = "pageSize", required = false) Integer pageSize,
            @RequestParam(name = "orderNo", required = false) String orderNo,
            @RequestParam(name = "payee", required = false) String payee,
            @RequestParam(name = "intermediary", required = false) String intermediary,
            @RequestParam(name = "channel", required = false) String channel,
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "createdAtFrom", required = false) Long createdAtFrom,
            @RequestParam(name = "createdAtTo", required = false) Long createdAtTo) {
        ErpOrderQuery q = new ErpOrderQuery();
        if (pageNum != null) q.setPageNum(pageNum);
        if (pageSize != null) q.setPageSize(pageSize);
        q.setOrderNo(orderNo);
        q.setPayee(payee);
        q.setIntermediary(intermediary);
        q.setChannel(channel);
        q.setStatus(status);
        q.setCreatedAtFrom(createdAtFrom);
        q.setCreatedAtTo(createdAtTo);
        return erpOrderService.listOrders(q);
    }

    @ApiName("收款订单详情")
    @ApiPermission("soyspay.order.query")
    @GetMapping("/erp/order/{orderNo}")
    public AjaxResult detail(@PathVariable(name = "orderNo") String orderNo) {
        return erpOrderService.getOrder(orderNo);
    }

    @ApiName("关闭收款订单")
    @ApiPermission("soyspay.order.close")
    @PutMapping("/erp/order/{orderNo}/close")
    public AjaxResult close(@PathVariable(name = "orderNo") String orderNo) {
        return erpOrderService.closeOrder(orderNo);
    }

    @ApiName("同步订单状态（向渠道查单）")
    @ApiPermission("soyspay.order.sync")
    @PutMapping("/erp/order/{orderNo}/sync")
    public AjaxResult sync(@PathVariable(name = "orderNo") String orderNo) {
        return erpOrderService.syncOrder(orderNo);
    }

    @ApiName("收款概览统计")
    @ApiPermission("soyspay.order.list")
    @GetMapping("/erp/order/stat")
    public AjaxResult stat() {
        return erpOrderService.stat();
    }

    @ApiName("支付渠道配置清单")
    @ApiPermission("soyspay.channel.list")
    @GetMapping("/erp/channel/list")
    public AjaxResult channelList() {
        return erpOrderService.listChannels();
    }

    @ApiName("修改支付渠道配置")
    @ApiPermission("soyspay.channel.edit")
    @PutMapping("/erp/channel/{id}")
    public AjaxResult updateChannel(
            @PathVariable(name = "id") String id,
            @RequestBody ChannelUpdateRequest req) {
        return erpOrderService.updateChannel(id,
                req == null ? null : req.getMerchantNo(),
                req == null ? null : req.getAppKey(),
                req == null ? null : req.getPrepayUrl(),
                req == null ? null : req.getEnabled(),
                req == null ? null : req.getName());
    }

    /** 渠道配置更新请求体（appKey 留空表示「不修改」）。 */
    public static class ChannelUpdateRequest {
        private String merchantNo;
        private String appKey;
        private String prepayUrl;
        private Boolean enabled;
        private String name;

        public String getMerchantNo() { return merchantNo; }
        public void setMerchantNo(String merchantNo) { this.merchantNo = merchantNo; }
        public String getAppKey() { return appKey; }
        public void setAppKey(String appKey) { this.appKey = appKey; }
        public String getPrepayUrl() { return prepayUrl; }
        public void setPrepayUrl(String prepayUrl) { this.prepayUrl = prepayUrl; }
        public Boolean getEnabled() { return enabled; }
        public void setEnabled(Boolean enabled) { this.enabled = enabled; }
        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
    }
}
