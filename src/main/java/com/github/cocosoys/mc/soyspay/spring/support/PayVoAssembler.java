package com.github.cocosoys.mc.soyspay.spring.support;

import com.github.cocosoys.mc.soyspay.spring.entity.po.PayOrder;
import com.github.cocosoys.mc.soyspay.spring.entity.vo.PayOrderVo;

import java.util.ArrayList;
import java.util.List;

/**
 * 订单 PO → VO 装配器：VO 的唯一构造入口。
 *
 * <p>PO（{@link PayOrder}）只描述存储，VO（{@link PayOrderVo}）只描述对外契约；
 * 两者字段不共享、不互相引用，转换规则集中在本类，避免在 service/controller 里
 * 各写一份 {@code new PayOrderVo()} 拼装。</p>
 *
 * <ul>
 *   <li>金额：{@code BigDecimal → toPlainString()}，避免科学计数法；</li>
 *   <li>状态：{@code Status.name()} 字符串，与历史 JSON 契约一致；</li>
 *   <li>有效期：由调用方传入（唯一来源 = config.yml），本类不自造默认值；</li>
 *   <li>{@code cashierUrl} 属于"下单响应"语境，不在此填充，由 service 层按需补齐。</li>
 * </ul>
 */
public final class PayVoAssembler {

    private PayVoAssembler() {
    }

    /**
     * 单个订单转换（不带有效期：仅供不关心倒计时的内部调用，VO 中该字段为 0）。
     *
     * @param o 持久化对象（null 返回空 VO，与历史行为一致）
     * @return 对外视图对象
     */
    public static PayOrderVo toVo(PayOrder o) {
        return toVo(o, 0L);
    }

    /**
     * 单个订单转换（带有效期）。
     *
     * @param o             持久化对象（null 返回空 VO，与历史行为一致）
     * @param expireSeconds 订单有效期（秒），来自 {@code OrderStore#getExpireSeconds()}；
     *                      非正数表示未配置，VO 中保持 0
     * @return 对外视图对象
     */
    public static PayOrderVo toVo(PayOrder o, long expireSeconds) {
        PayOrderVo vo = new PayOrderVo();
        if (o == null) {
            return vo;
        }
        vo.setOrderNo(o.getOrderNo());
        vo.setPayee(o.getPayee());
        vo.setIntermediary(o.getIntermediary());
        vo.setAmount(o.getAmount() == null ? null : o.getAmount().toPlainString());
        vo.setChannel(o.getChannel());
        vo.setStatus(o.getStatus() == null ? null : o.getStatus().name());
        vo.setCreatedAt(o.getCreatedAt());
        vo.setExpireSeconds(expireSeconds <= 0 ? 0
                : (expireSeconds > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) expireSeconds));
        vo.setPaidAt(o.getPaidAt());
        vo.setPayerId(o.getPayerId());
        vo.setChannelOrderNo(o.getChannelOrderNo());
        vo.setPayUrl(o.getPayUrl());
        vo.setNote(o.getNote());
        return vo;
    }

    /**
     * 批量转换（null 元素跳过，避免列表里出现空行）。
     *
     * @param orders 持久化对象列表（null/空返回空列表）
     * @return 视图对象列表
     */
    public static List<PayOrderVo> toVoList(List<PayOrder> orders) {
        List<PayOrderVo> list = new ArrayList<>();
        if (orders == null || orders.isEmpty()) {
            return list;
        }
        for (PayOrder o : orders) {
            if (o != null) {
                list.add(toVo(o));
            }
        }
        return list;
    }
}
