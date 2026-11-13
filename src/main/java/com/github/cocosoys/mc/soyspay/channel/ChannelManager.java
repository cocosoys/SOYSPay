package com.github.cocosoys.mc.soyspay.channel;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 支付渠道注册表：按 config.yml 的 {@code channels} 段装载适配器，按渠道标识查找。
 *
 * <p>装载规则：</p>
 * <ul>
 *   <li>{@code channels.<id>.enabled: false} → 跳过；</li>
 *   <li>{@code type: mock} → 内置 {@link MockAdapter}；</li>
 *   <li>其它 type → 查已注册的 {@link ChannelFactory}（真实聚合商接入点），
 *       未注册工厂时记录警告并跳过，不影响其余渠道。</li>
 * </ul>
 *
 * <p>接入真实服务商只需在 {@code SoysPayExpansion} 中：
 * {@code channelManager.registerFactory("shouqianba", (cfg, ctx) -> new ShouqianbaAdapter(cfg, ctx));}</p>
 */
public class ChannelManager {

    /** 渠道适配器工厂：真实聚合商在装配处注册，按 config 的 type 创建实例。 */
    public interface ChannelFactory {
        ChannelAdapter create(ChannelConfig cfg, ChannelContext ctx);
    }

    private final Map<String, ChannelAdapter> adapters = new LinkedHashMap<String, ChannelAdapter>();
    private final Map<String, ChannelFactory> factories = new LinkedHashMap<String, ChannelFactory>();
    /** 渠道标识 → 配置视图（reload 时重建）。 */
    private final Map<String, ChannelConfig> configMap = new LinkedHashMap<String, ChannelConfig>();
    /** 未指定渠道时使用的兜底适配器（仅 mock 可用时非空）。 */
    private ChannelAdapter defaultAdapter;
    private ChannelContext context;

    /** 注册渠道工厂（重复注册覆盖）。 */
    public void registerFactory(String type, ChannelFactory factory) {
        if (type == null || factory == null) {
            return;
        }
        factories.put(type.trim().toLowerCase(), factory);
    }

    /** 按 config.yml 重装全部渠道（{@code /soyshttp reload} 时可重复调用）。 */
    public void reload(FileConfiguration config, ChannelContext ctx) {
        this.context = ctx;
        adapters.clear();
        configMap.clear();
        defaultAdapter = null;

        ConfigurationSection root = config == null ? null : config.getConfigurationSection("channels");
        if (root == null) {
            registerMock();
            return;
        }
        for (String id : root.getKeys(false)) {
            ChannelConfig cfg = ChannelConfig.from(id, root.getConfigurationSection(id));
            configMap.put(cfg.getId(), cfg);
            if (!cfg.isEnabled()) {
                continue;
            }
            if (MockAdapter.CHANNEL.equals(cfg.getType())) {
                registerMock();
                continue;
            }
            ChannelFactory factory = factories.get(cfg.getType());
            if (factory == null) {
                logger().warning("渠道 " + cfg.getId() + " 的 type=" + cfg.getType()
                        + " 未注册适配器工厂，已跳过（请在 SoysPayExpansion 中 registerFactory）。");
                continue;
            }
            register(factory.create(cfg, ctx));
        }
    }

    /** 注册/覆盖一个渠道适配器。 */
    public void register(ChannelAdapter adapter) {
        if (adapter == null) {
            return;
        }
        adapters.put(adapter.channel(), adapter);
    }

    /** 严格按标识取适配器：不存在/未启用返回 null（回调链路使用，不做 Mock 兜底）。 */
    public ChannelAdapter find(String channel) {
        if (channel == null || channel.trim().isEmpty()) {
            return null;
        }
        return adapters.get(channel.trim().toLowerCase());
    }

    /** 按标识取适配器；为空或未知时回退 {@link #defaultAdapter}（可能为 null）。 */
    public ChannelAdapter get(String channel) {
        ChannelAdapter a = find(channel);
        return a == null ? defaultAdapter : a;
    }

    /** 全部已加载渠道配置（含未启用的，用于 ERP 渠道配置列表）。 */
    public Collection<ChannelConfig> configs() {
        return Collections.unmodifiableCollection(configMap.values());
    }

    /** 全部已启用渠道适配器（展示用 VO 由 service 实现层组装）。 */
    public Collection<ChannelAdapter> channels() {
        return Collections.unmodifiableCollection(adapters.values());
    }

    /** 当前渠道运行时上下文（供外部查询回调地址等）。 */
    public ChannelContext context() {
        return context;
    }

    private void registerMock() {
        MockAdapter mock = new MockAdapter();
        adapters.put(mock.channel(), mock);
        if (defaultAdapter == null) {
            defaultAdapter = mock;
        }
    }

    private static java.util.logging.Logger logger() {
        return JavaPlugin.getProvidingPlugin(ChannelManager.class).getLogger();
    }
}
