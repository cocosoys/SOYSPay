package com.github.cocosoys.mc.soyspay.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyspay.spring.entity.OrderCreateRequest;

/**
 * 收款订单服务（抽象契约）：收敛下单 / 查单 / 支付确认 / 渠道清单的全部业务规则。
 *
 * <p>控制器层只做注解映射与委托；参数校验、预下单编排、回调验签与状态机推进
 * 均由实现层（{@code com.github.cocosoys.mc.soyspay.spring.impl.PayOrderServiceImpl}）完成，
 * 与 MCERP / SOYSHTTPOverMC 的 service 抽象层约定保持一致。</p>
 */
public interface PayOrderService {

    /**
     * 创建收款订单：校验请求 → 落库 → 渠道预下单 → 回写支付链接与渠道单号。
     *
     * @param req 下单请求体（收款方 / 中间账户 / 交易额 / 渠道 / 备注）
     * @return 成功：订单 VO（含 cashierUrl 收银台链接）；失败：错误信息
     */
    AjaxResult createOrder(OrderCreateRequest req);

    /**
     * 查询订单（收银台轮询用）。
     *
     * @param orderNo 交易码
     * @return 成功：订单 VO；404：订单不存在
     */
    AjaxResult queryOrder(String orderNo);

    /**
     * 模拟支付（Mock 渠道）：走与真实渠道一致的"校验 → 解析 → 推进状态机"流程。
     *
     * @param orderNo 交易码
     * @return 成功：支付后的订单 VO；失败：错误信息
     */
    AjaxResult mockPay(String orderNo);

    /**
     * 渠道异步回调（统一入口）：按渠道标识取适配器 → 验签 → 解析 → 幂等推进状态机。
     *
     * @param channel 渠道标识（回调 URL 中的 {@code {channel}}）
     * @param body    原始回调报文（{@code key=value&key2=value2}）
     * @return 成功：支付后的订单 VO（重复通知也返回成功，幂等）；失败：错误信息
     */
    AjaxResult notifyChannel(String channel, String body);

    /**
     * 可用支付渠道清单。
     *
     * @return 渠道 VO 列表（channel / name / mock）
     */
    AjaxResult listChannels();
}
