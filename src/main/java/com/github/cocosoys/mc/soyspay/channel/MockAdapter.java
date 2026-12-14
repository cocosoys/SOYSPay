package com.github.cocosoys.mc.soyspay.channel;

import com.github.cocosoys.mc.soyspay.spring.entity.po.PayOrder;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 模拟支付渠道（开发/联调用，不接真实资金）：让全链路"下单 → 二维码 → 收银台 → 支付 → 状态机"
 * 在无真实商户资质时也能完整跑通。
 *
 * <p>行为约定：
 * <ul>
 *   <li>预下单：生成渠道订单号 {@code MOCK-<交易码>}，并把二维码内容指向本插件收银台页
 *       （真实聚合商会返回其自身收银台 URL，由客户扫码后在其 App 内完成支付）。</li>
 *   <li>回调校验：Mock 无签名，恒为 true（真实渠道此处做签名/HMAC 校验）。</li>
 *   <li>回调解析：恒返回"支付成功"，付款方记为 {@code mock-user}。</li>
 * </ul>
 * 替换真实聚合商时，仅需新增对应 Adapter 实现同样的三个方法，无需改动其余代码。</p>
 */
public class MockAdapter implements ChannelAdapter {

    /** 渠道标识。 */
    public static final String CHANNEL = "mock";

    /** 收银台页面挂载路径（路由前缀用插件名 SOYSPay，非 identifier soyspay）。 */
    private static final String CASHIER_PATH = "/web/plugins/SOYSPay/pay.html";

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public PrepayResult prepay(PayOrder order) {
        String channelOrderNo = "MOCK-" + order.getOrderNo();
        // 模拟环境：二维码内容直接指向收银台页（真实渠道应返回其支付页 URL）
        String payUrl = CASHIER_PATH + "?order=" + order.getOrderNo();
        // 有效期不在此写死：由 PayOrderServiceImpl 统一从 OrderStore（config.yml 单一来源）注入
        return PrepayResult.of(payUrl, channelOrderNo);
    }

    @Override
    public boolean verifyNotify(Map<String, String> params, String rawBody, String signature) {
        // Mock 无签名校验；真实渠道在此用密钥验签（HMAC-SHA256 / RSA 等）。
        return true;
    }

    @Override
    public PayNotify parseNotify(Map<String, String> params) {
        PayNotify n = new PayNotify();
        n.setChannelOrderNo(params == null ? null : params.get("channelOrderNo"));
        n.setPaid(true);
        n.setPaidAmount(BigDecimal.ZERO); // 金额以订单为准，回调仅作确认
        n.setPayerId("mock-user");
        n.setRaw(params == null ? null : params.toString());
        return n;
    }

    @Override
    public PayNotify queryOrder(PayOrder order) {
        // Mock 渠道无持久化状态，不支持主动查单（返回 null 让服务层提示）
        return null;
    }

    /** 构造演示用回调参数（模拟渠道异步通知报文）。 */
    public static Map<String, String> demoCallbackParams(String channelOrderNo) {
        Map<String, String> p = new HashMap<String, String>();
        p.put("channelOrderNo", channelOrderNo);
        p.put("paid", "true");
        p.put("payerId", "mock-user");
        return p;
    }
}
