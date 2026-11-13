package com.github.cocosoys.mc.soyspay.spring.impl;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyspay.channel.ChannelAdapter;
import com.github.cocosoys.mc.soyspay.channel.ChannelManager;
import com.github.cocosoys.mc.soyspay.channel.MockAdapter;
import com.github.cocosoys.mc.soyspay.channel.PayNotify;
import com.github.cocosoys.mc.soyspay.channel.PrepayResult;
import com.github.cocosoys.mc.soyspay.spring.entity.OrderCreateRequest;
import com.github.cocosoys.mc.soyspay.spring.entity.po.PayOrder;
import com.github.cocosoys.mc.soyspay.spring.entity.vo.ChannelVo;
import com.github.cocosoys.mc.soyspay.spring.entity.vo.PayOrderVo;
import com.github.cocosoys.mc.soyspay.spring.support.PayVoAssembler;
import com.github.cocosoys.mc.soyspay.spring.service.PayOrderService;
import com.github.cocosoys.mc.soyspay.store.OrderStore;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 收款订单服务实现：实现 {@link PayOrderService} 抽象层的全部业务规则与"事务"——
 * 参数校验、预下单编排、回调验签/解析、订单状态机推进与持久化。
 *
 * <p>基础设施依赖 {@link OrderStore}（订单存储）与 {@link ChannelManager}（渠道注册表）；
 * 对外输出一律经 VO 实体化（{@link PayOrderVo} / {@link ChannelVo}）。</p>
 */
public class PayOrderServiceImpl implements PayOrderService {

    private final OrderStore orderStore;
    private final ChannelManager channelManager;

    public PayOrderServiceImpl(OrderStore orderStore, ChannelManager channelManager) {
        this.orderStore = orderStore;
        this.channelManager = channelManager;
    }

    @Override
    public AjaxResult createOrder(OrderCreateRequest req) {
        if (req == null) {
            return AjaxResult.error("请求体为空");
        }
        if (req.getPayee() == null || req.getPayee().trim().isEmpty()) {
            return AjaxResult.error("收款方不能为空");
        }
        if (req.getAmount() == null || req.getAmount().trim().isEmpty()) {
            return AjaxResult.error("交易额不能为空");
        }
        BigDecimal amt;
        try {
            amt = new BigDecimal(req.getAmount().trim());
        } catch (RuntimeException e) {
            return AjaxResult.error("交易额格式非法，需为数字（元）");
        }
        if (amt.compareTo(BigDecimal.ZERO) <= 0) {
            return AjaxResult.error("交易额必须大于 0");
        }

        String orderNo = orderStore.createOrder(req);
        PayOrder order = orderStore.get(orderNo);
        if (order == null) {
            return AjaxResult.error("订单创建失败");
        }

        // 预下单：取回支付链接与渠道订单号
        ChannelAdapter adapter = channelManager.find(order.getChannel());
        if (adapter == null) {
            adapter = channelManager.get(null);
        }
        if (adapter == null) {
            return AjaxResult.error("支付渠道未启用：" + order.getChannel());
        }
        PrepayResult prepay = adapter.prepay(order);
        order.setPayUrl(prepay.getPayUrl());
        order.setChannelOrderNo(prepay.getChannelOrderNo());
        orderStore.save(order);

        PayOrderVo vo = PayVoAssembler.toVo(order);
        vo.setCashierUrl(prepay.getPayUrl());
        return AjaxResult.success("下单成功，请扫码支付", vo);
    }

    @Override
    public AjaxResult queryOrder(String orderNo) {
        PayOrder o = orderStore.get(orderNo);
        if (o == null) {
            return AjaxResult.notFound("订单不存在");
        }
        return AjaxResult.success(PayVoAssembler.toVo(o));
    }

    @Override
    public AjaxResult mockPay(String orderNo) {
        return doMockPay(orderNo);
    }

    @Override
    public AjaxResult notifyChannel(String channel, String body) {
        ChannelAdapter adapter = channelManager.find(channel);
        if (adapter == null) {
            return AjaxResult.error("渠道未启用或不存在: " + channel);
        }
        Map<String, String> params = parseQuery(body);
        if (!adapter.verifyNotify(params, body, params.get("sign"))) {
            return AjaxResult.error("回调验签失败");
        }
        PayNotify notify = adapter.parseNotify(params);
        if (notify == null || !notify.isPaid()) {
            return AjaxResult.error("渠道通知非支付成功");
        }

        String orderNo = params.get("orderNo");
        PayOrder o = orderNo != null && !orderNo.trim().isEmpty()
                ? orderStore.get(orderNo)
                : orderStore.findByChannelOrderNo(params.get("channelOrderNo"));
        if (o == null) {
            return AjaxResult.notFound("订单不存在");
        }
        if (!adapter.channel().equals(o.getChannel())) {
            return AjaxResult.error("回调渠道与订单渠道不一致");
        }
        // 幂等：已支付订单重复通知按成功返回，避免渠道持续重推
        if (o.getStatus() == PayOrder.Status.PAID) {
            return AjaxResult.success("重复通知，已处理", PayVoAssembler.toVo(o));
        }
        if (o.getStatus() != PayOrder.Status.PENDING) {
            return AjaxResult.error("订单状态不可支付：" + o.getStatus());
        }
        // 金额以回调为准：回调带实付金额时必须与订单一致
        if (notify.getPaidAmount() != null && notify.getPaidAmount().compareTo(BigDecimal.ZERO) > 0
                && o.getAmount() != null
                && notify.getPaidAmount().compareTo(o.getAmount()) != 0) {
            return AjaxResult.error("回调金额与订单金额不一致");
        }
        if (!orderStore.markPaid(o.getOrderNo(), notify)) {
            return AjaxResult.error("支付确认失败：订单状态异常");
        }
        return AjaxResult.success("支付成功", PayVoAssembler.toVo(orderStore.get(o.getOrderNo())));
    }

    @Override
    public AjaxResult listChannels() {
        List<ChannelVo> list = new ArrayList<ChannelVo>();
        for (ChannelAdapter a : channelManager.channels()) {
            list.add(new ChannelVo(a.channel(), channelName(a.channel()), a instanceof MockAdapter));
        }
        return AjaxResult.success(list);
    }

    /** 模拟支付核心：走与真实渠道一致的"校验 → 解析 → 推进状态机"流程。 */
    private AjaxResult doMockPay(String orderNo) {
        if (orderNo == null || orderNo.trim().isEmpty()) {
            return AjaxResult.error("订单号缺失");
        }
        PayOrder o = orderStore.get(orderNo.trim());
        if (o == null) {
            return AjaxResult.notFound("订单不存在");
        }
        if (o.getStatus() != PayOrder.Status.PENDING) {
            return AjaxResult.error("订单不可支付，当前状态：" + o.getStatus());
        }

        ChannelAdapter adapter = channelManager.get(o.getChannel());
        Map<String, String> params = MockAdapter.demoCallbackParams(o.getChannelOrderNo());
        if (!adapter.verifyNotify(params, "", null)) {
            return AjaxResult.error("回调校验失败");
        }
        PayNotify notify = adapter.parseNotify(params);
        if (!notify.isPaid()) {
            return AjaxResult.error("渠道返回未支付");
        }
        boolean ok = orderStore.markPaid(orderNo.trim(), notify);
        if (!ok) {
            return AjaxResult.error("支付确认失败：订单状态异常");
        }
        return AjaxResult.success("支付成功", PayVoAssembler.toVo(orderStore.get(orderNo.trim())));
    }

    /** 渠道显示名（展示层文案，收敛在实现层）。 */
    private static String channelName(String channel) {
        if ("mock".equals(channel)) {
            return "模拟支付（开发联调）";
        }
        return channel;
    }

    /** 简易 {@code key=value&key2=value2} 解析（兼容模拟回调体）。 */
    private static Map<String, String> parseQuery(String body) {
        Map<String, String> map = new LinkedHashMap<String, String>();
        if (body == null || body.trim().isEmpty()) {
            return map;
        }
        String[] pairs = body.split("&");
        for (String pair : pairs) {
            int idx = pair.indexOf('=');
            if (idx < 0) {
                map.put(pair.trim(), "");
            } else {
                map.put(pair.substring(0, idx).trim(), pair.substring(idx + 1).trim());
            }
        }
        return map;
    }
}
