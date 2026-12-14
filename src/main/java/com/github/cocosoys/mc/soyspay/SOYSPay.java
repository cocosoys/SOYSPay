package com.github.cocosoys.mc.soyspay;

import com.github.cocosoys.mc.soyspay.erp.SoysPayErpExpansion;
import com.github.cocosoys.mc.soyspay.i18n.SoysPayI18n;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * SOYSPay 主插件入口。
 *
 * <p>本插件作为 SOYSHTTPOverMC 的扩展（expansion）运行：所有 Web 端点与页面托管
 * 均交由 {@link SoysPayExpansion} 在 {@link #onEnable()} 中经 {@code SoysExpansion.register()}
 * 注册到 SOYSHTTPOverMC 网关，自身不启动任何 HTTP 服务。</p>
 */
public final class SOYSPay extends JavaPlugin {

    private SoysPayExpansion expansion;
    private SoysPayErpExpansion erpExpansion;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        // 语言包：释放 language/zh_cn.yml、en_us.yml 并注册到主插件 I18n（未命中回退内联中文）
        SoysPayI18n.register(this);
        expansion = new SoysPayExpansion();
        if (!expansion.register()) {
            getLogger().severe("SOYSPay 扩展注册失败：请确认 SOYSHTTPOverMC 已加载且 identifier 未冲突。");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getLogger().info("SOYSPay 已作为 SOYSHTTPOverMC 扩展注册成功（identifier=soyspay）。");

        // 可选接入 MCERP 管理面：只有装了就登记菜单，未装则 SOYSPay 独立运行
        if (getServer().getPluginManager().isPluginEnabled("MCERP")) {
            erpExpansion = new SoysPayErpExpansion();
            if (!erpExpansion.register()) {
                erpExpansion = null;
                getLogger().warning("SOYSPay 的 MCERP 菜单登记失败（不影响收银端点）。");
            } else {
                getLogger().info("SOYSPay 已登记到 MCERP 管理面（收款管理 → 收款订单）。");
            }
        } else {
            getLogger().info("未检测到 MCERP，跳过 ERP 菜单登记。");
        }
    }

    @Override
    public void onDisable() {
        if (erpExpansion != null) {
            erpExpansion.unregister();
            erpExpansion = null;
        }
        if (expansion != null) {
            expansion.unregister();
        }
    }
}
