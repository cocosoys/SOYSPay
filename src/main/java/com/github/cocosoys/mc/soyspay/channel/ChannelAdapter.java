package com.github.cocosoys.mc.soyspay.channel;

import com.github.cocosoys.mc.soyspay.spring.entity.po.PayOrder;

import java.util.Map;

/**
 * 支付渠道适配器：屏蔽不同聚合服务商（收钱吧 / 拉卡拉 / 汇付天下 …）的差异，
 * 对外提供统一的 预下单 / 回调校验 / 回调解析 / 主动查单 四件套。
 *
 * <p>接入真实服务商时只需新增一个实现类（如 {@code ShouqianbaAdapter}），
 * 经 {@link com.github.cocosoys.mc.soyspay.channel.ChannelManager#register(ChannelAdapter)}
 * 注册即可，订单/收银台/状态机代码零改动。</p>
 */
public interface ChannelAdapter {

    /** 渠道唯一标识（与下单请求的 channel 字段对应）。 */
    String channel();

    /**
     * 预下单：向渠道发起下单，取回支付链接/二维码内容与渠道订单号。
     *
     * @param order 已落库的收款订单（含收款方、交易额、中间账户等）
     * @return 预下单结果（payUrl / channelOrderNo / 有效期等）
     */
    PrepayResult prepay(PayOrder order);

    /**
     * 校验异步回调的签名与完整性（防伪造）。
     *
     * @param params    回调参数表
     * @param rawBody   原始请求体（部分渠道用 raw body 验签）
     * @param signature 渠道签名（可能为 null，视渠道而定）
     * @return true=校验通过
     */
    boolean verifyNotify(Map<String, String> params, String rawBody, String signature);

    /**
     * 将渠道回调参数解析为统一的支付通知对象。
     *
     * @param params 回调参数表
     * @return 统一支付通知（含是否支付成功、实付金额、付款方等）
     */
    PayNotify parseNotify(Map<String, String> params);

    /**
     * 主动查单：向渠道查询某订单的当前状态（用于 ERP 管理面的「同步订单状态」）。
     *
     * <p>不是所有渠道都支持主动查单；不支持时返回 null，服务层会提示「该渠道不支持主动查单」。</p>
     *
     * @param order 本地订单（含 channelOrderNo，渠道侧查单主键）
     * @return 统一支付通知（{@link PayNotify#isPaid()} 决定状态机推进）；null=不支持
     */
    PayNotify queryOrder(PayOrder order);
}
