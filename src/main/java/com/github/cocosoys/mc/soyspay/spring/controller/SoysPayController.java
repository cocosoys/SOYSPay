package com.github.cocosoys.mc.soyspay.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.Anonymous;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPermission;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PathVariable;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PostMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyspay.spring.entity.OrderCreateRequest;
import com.github.cocosoys.mc.soyspay.spring.service.PayOrderService;

/**
 * SOYSPay 业务端点（控制器层：只做注解映射与委托，业务实现在
 * {@link com.github.cocosoys.mc.soyspay.spring.impl.PayOrderServiceImpl}）。
 *
 * <p>端点（均自动挂前缀 {@code /api/plugins/SOYSPay}，前缀取 plugin.yml 的插件名）：
 * <ul>
 *   <li>{@code POST /order/create}      操作员下单 → 生成交易码 + 预下单 → 返回收银台链接</li>
 *   <li>{@code GET  /order/{orderNo}}   查询订单（收银台轮询用）</li>
 *   <li>{@code GET  /mock/pay/{orderNo}} 模拟支付（Mock 渠道：浏览器按钮触发，等价于渠道异步回调）</li>
 *   <li>{@code GET  /channels}          可用支付渠道清单</li>
 * </ul>
 * 渠道异步回调 {@code POST /notify/{channel}} 见 {@link SoysPayNotifyController}。
 * </p>
 */
public class SoysPayController {

    private final PayOrderService payOrderService;

    public SoysPayController(PayOrderService payOrderService) {
        this.payOrderService = payOrderService;
    }

    @ApiName("创建收款订单")
    @ApiPermission("soyspay.order.create")
    @PostMapping("/order/create")
    public AjaxResult create(@RequestBody OrderCreateRequest req) {
        return payOrderService.createOrder(req);
    }

    @ApiName("查询订单状态")
    @Anonymous
    @GetMapping("/order/{orderNo}")
    public AjaxResult query(@PathVariable(name = "orderNo") String orderNo) {
        return payOrderService.queryOrder(orderNo);
    }

    @ApiName("模拟支付（Mock 渠道）")
    @Anonymous
    @GetMapping("/mock/pay/{orderNo}")
    public AjaxResult mockPay(@PathVariable(name = "orderNo") String orderNo) {
        return payOrderService.mockPay(orderNo);
    }

    @ApiName("可用支付渠道")
    @Anonymous
    @GetMapping("/channels")
    public AjaxResult channels() {
        return payOrderService.listChannels();
    }
}
