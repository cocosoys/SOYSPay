package com.github.cocosoys.mc.soyspay.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.util.TableDataInfo;
import com.github.cocosoys.mc.soyspay.spring.entity.ErpOrderQuery;

/**
 * ERP 管理面业务服务（抽象契约）：订单分页查询/详情/关单/统计 + 渠道配置。
 *
 * <p>控制器层只做注解映射与委托；全部业务规则在实现层。</p>
 */
public interface ErpOrderService {

    /** 订单分页 + 筛选。 */
    TableDataInfo listOrders(ErpOrderQuery query);

    /** 订单详情（对账用）。 */
    AjaxResult getOrder(String orderNo);

    /** 关单：PENDING → CLOSED（已 PAID/EXPIRED 拒绝）。 */
    AjaxResult closeOrder(String orderNo);

    /** 渠道异步查单同步（调用真实渠道查单接口）。 */
    AjaxResult syncOrder(String orderNo);

    /** 概览统计：今日笔数/金额、成功率、全系统待支付数。 */
    AjaxResult stat();

    /** 渠道配置清单（appKey 脱敏）。 */
    AjaxResult listChannels();

    /** 修改渠道配置（内存生效 + 持久化）。 */
    AjaxResult updateChannel(String id, String merchantNo, String appKey, String prepayUrl,
                             Boolean enabled, String name);
}
