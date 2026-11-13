package com.github.cocosoys.mc.soyspay.channel;

import com.github.cocosoys.mc.soyshttpovermc.web.HttpResponse;
import com.github.cocosoys.mc.soyspay.spring.entity.po.PayOrder;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 真实聚合商渠道的骨架基类：统一用框架 {@code HttpClientApi} 出站，
 * 把「四件套」收敛为五个厂商相关的抽象方法，子类只填路径/参数/验签/解析。
 *
 * <p>子类示例（选定厂商后按文档实现）：</p>
 * <pre>{@code
 * public final class ShouqianbaAdapter extends HttpChannelAdapter {
 *     protected PrepayResult doPrepay(PayOrder order) { ... }
 *     protected boolean doVerifyNotify(Map<String,String> p, String raw, String sign) { ... }
 *     protected PayNotify doParseNotify(Map<String,String> p) { ... }
 *     protected PayNotify doQueryOrder(PayOrder order) { ... } // 不支持则 return null
 * }
 * }</pre>
 *
 * <p>回调地址由 {@link ChannelContext#notifyUrl(String)} 统一生成，子类直接 {@link #notifyUrl()} 取用。</p>
 */
public abstract class HttpChannelAdapter implements ChannelAdapter {

    /** 渠道配置（商户号 / 密钥 / 预下单地址）。 */
    protected final ChannelConfig cfg;
    /** 运行时上下文（HTTP 客户端 + 地址拼装）。 */
    protected final ChannelContext ctx;

    protected HttpChannelAdapter(ChannelConfig cfg, ChannelContext ctx) {
        this.cfg = cfg;
        this.ctx = ctx;
    }

    @Override
    public final String channel() {
        return cfg.getId();
    }

    @Override
    public final PrepayResult prepay(PayOrder order) {
        return doPrepay(order);
    }

    @Override
    public final boolean verifyNotify(Map<String, String> params, String rawBody, String signature) {
        return doVerifyNotify(params, rawBody, signature);
    }

    @Override
    public final PayNotify parseNotify(Map<String, String> params) {
        return doParseNotify(params);
    }

    @Override
    public final PayNotify queryOrder(PayOrder order) {
        return doQueryOrder(order);
    }

    // ===== 厂商实现点 =====

    /** 拼参数 → 调 {@link #postJson}/{@link #postForm} → 解析响应为统一预下单结果。 */
    protected abstract PrepayResult doPrepay(PayOrder order);

    /** 按厂商规则验签（HMAC/RSA/证书等），无签名概念的渠道可返回 true。 */
    protected abstract boolean doVerifyNotify(Map<String, String> params, String rawBody, String signature);

    /** 把厂商回调报文解析为统一 {@link PayNotify}。 */
    protected abstract PayNotify doParseNotify(Map<String, String> params);

    /** 主动查单：调渠道查单接口 → 解析为统一 {@link PayNotify}；不支持则 return null。 */
    protected abstract PayNotify doQueryOrder(PayOrder order);

    // ===== 通用工具 =====

    /** 当前渠道的异步回调地址。 */
    protected final String notifyUrl() {
        return ctx.notifyUrl(cfg.getId());
    }

    /** 发送 JSON 请求。 */
    protected final HttpResponse postJson(String url, String json) {
        return ctx.httpClient().sendPost(url, headers("application/json; charset=UTF-8"),
                (json == null ? "" : json).getBytes(StandardCharsets.UTF_8));
    }

    /** 发送表单请求（{@code application/x-www-form-urlencoded}）。 */
    protected final HttpResponse postForm(String url, String form) {
        return ctx.httpClient().sendPost(url, headers("application/x-www-form-urlencoded; charset=UTF-8"),
                (form == null ? "" : form).getBytes(StandardCharsets.UTF_8));
    }

    /** GET 请求。 */
    protected final HttpResponse get(String url) {
        return ctx.httpClient().sendGet(url, headers(null));
    }

    /** 追加签名类请求头，子类按需覆写扩展。 */
    protected Map<String, String> headers(String contentType) {
        Map<String, String> h = new LinkedHashMap<String, String>();
        if (contentType != null) {
            h.put("Content-Type", contentType);
        }
        return h;
    }

    /** URL 编码（表单拼接用）。 */
    protected static String enc(String v) {
        try {
            return URLEncoder.encode(v == null ? "" : v, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            return v == null ? "" : v;
        }
    }
}
