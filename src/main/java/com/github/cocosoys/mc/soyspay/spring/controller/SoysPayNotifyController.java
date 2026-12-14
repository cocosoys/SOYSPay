package com.github.cocosoys.mc.soyspay.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.Anonymous;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PathVariable;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PostMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyspay.spring.service.PayOrderService;
import com.github.cocosoys.mc.soyspay.spring.support.SoysPayTexts;

/**
 * 支付渠道异步回调端点（控制器层：只做映射与委托）。
 *
 * <p>{@code POST /notify/{channel}} 必须匿名：回调由聚合商服务器发起，不可能携带玩家登录凭证。
 * 安全性由适配器验签（{@code ChannelAdapter#verifyNotify}）+ 金额核对 + 渠道单号防重保证，
 * 业务实现在 {@link com.github.cocosoys.mc.soyspay.spring.impl.PayOrderServiceImpl#notifyChannel}。</p>
 */
public class SoysPayNotifyController {

    private final PayOrderService payOrderService;

    public SoysPayNotifyController(PayOrderService payOrderService) {
        this.payOrderService = payOrderService;
    }

    @ApiName(SoysPayTexts.API_NOTIFY)
    @Anonymous
    @PostMapping("/notify/{channel}")
    public AjaxResult notifyChannel(@PathVariable(name = "channel") String channel,
                                    @RequestBody String body) {
        return payOrderService.notifyChannel(channel, body);
    }
}
