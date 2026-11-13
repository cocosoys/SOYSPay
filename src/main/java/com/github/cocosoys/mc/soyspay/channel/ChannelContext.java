package com.github.cocosoys.mc.soyspay.channel;

import com.github.cocosoys.mc.soyshttpovermc.api.ApiToolkitApi;
import com.github.cocosoys.mc.soyshttpovermc.api.HttpClientApi;

/**
 * 渠道运行时上下文：聚合商适配器需要的出站 HTTP 客户端与公网地址拼装能力。
 *
 * <p>由 {@code SoysPayExpansion} 在注册回调时用框架 API 构造，
 * 之后注入给每个 {@link HttpChannelAdapter}，适配器据此发起真实请求、生成回调地址。</p>
 */
public final class ChannelContext {

    private final HttpClientApi httpClient;
    private final ApiToolkitApi toolkit;
    private final String pluginName;
    /** config.yml 的 notify.public-base-url（可空 → 自动按网关对外地址拼装）。 */
    private final String publicBaseUrl;

    public ChannelContext(HttpClientApi httpClient, ApiToolkitApi toolkit,
                          String pluginName, String publicBaseUrl) {
        this.httpClient = httpClient;
        this.toolkit = toolkit;
        this.pluginName = pluginName;
        this.publicBaseUrl = publicBaseUrl;
    }

    public HttpClientApi httpClient() {
        return httpClient;
    }

    public ApiToolkitApi toolkit() {
        return toolkit;
    }

    /** 本插件注解式 API 前缀，如 {@code /api/plugins/SOYSPay}。 */
    public String apiBase() {
        return toolkit == null ? "" : toolkit.apiFullPrefix(pluginName);
    }

    /** 某渠道的异步回调地址（聚合商后台填写用）。 */
    public String notifyUrl(String channel) {
        String base = publicBaseUrl == null ? "" : publicBaseUrl.trim();
        if (!base.isEmpty()) {
            return stripTrailingSlash(base) + "/notify/" + channel;
        }
        if (toolkit == null) {
            return apiBase() + "/notify/" + channel;
        }
        String host = toolkit.host();
        int port = toolkit.port();
        String scheme = toolkit.scheme();
        boolean defaultPort = ("https".equalsIgnoreCase(scheme) && port == 443)
                || ("http".equalsIgnoreCase(scheme) && port == 80);
        if (port > 0 && !defaultPort) {
            host = host + ":" + port;
        }
        return scheme + "://" + host + apiBase() + "/notify/" + channel;
    }

    private static String stripTrailingSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }
}
