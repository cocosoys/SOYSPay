package com.github.cocosoys.mc.soyspay.i18n;

import com.github.cocosoys.mc.soyshttpovermc.i18n.I18n;
import com.github.cocosoys.mc.soyshttpovermc.spi.Platforms;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;

/**
 * SOYSPay 国际化门面：桥接主插件 SOYSHTTPOverMC 的 {@link I18n} 机制。
 *
 * <p>与 MCERP 的 {@code McerpI18n} 同构，不发明第二套机制：</p>
 * <ul>
 *   <li><b>注册</b>：{@link #register(JavaPlugin)} 在 {@code onEnable} 时调用——把
 *       {@code resources/language/zh_cn.yml}、{@code en_us.yml} 释放到
 *       {@code plugins/SOYSPay/language/}，再经 {@link I18n#registerLanguageSource}
 *       分别登记为 zh_cn / en_us 语言源（注册后立即重载生效）。实际语言由主插件
 *       {@code soys.i18n.language} 决定，未配置时默认 zh_cn。</li>
 *   <li><b>取值</b>：{@link #t(String, String, Object...)} 直接委托 {@link I18n#t}，
 *       key 统一 {@code soyspay.} 前缀避免与主插件/MCERP 键冲突；未命中回退 fallback
 *       （即内联中文原文），语言包缺失时行为与改造前完全一致。</li>
 * </ul>
 *
 * <p>注意：{@code @ApiName} 注解值必须编译期常量，无法走本类，见
 * {@link com.github.cocosoys.mc.soyspay.spring.support.SoysPayTexts}。</p>
 */
public final class SoysPayI18n {

    /** 语言源名称（/soyshttp lang sources 展示用）。 */
    private static final String SOURCE_NAME = "soyspay";
    /** 语言源描述。 */
    private static final String SOURCE_DESC = "SOYSPay 消息";
    /** 简体中文语言代码。 */
    private static final String LANGUAGE_ZH_CN = "zh_cn";
    /** 英文语言代码。 */
    private static final String LANGUAGE_EN_US = "en_us";

    private SoysPayI18n() {
    }

    /**
     * 注册 SOYSPay 语言包到主插件语言资源包（幂等思路：重复调用仅重复登记同名源，
     * 主插件按注册顺序覆盖同名键，最终文本一致）。
     *
     * @param plugin SOYSPay 主类（用于释放语言资源 + 定位语言文件夹）
     */
    public static void register(JavaPlugin plugin) {
        if (plugin == null) {
            return;
        }
        // 1. 释放 jar 内语言资源 → plugins/SOYSPay/language/<语言>.yml（已存在则不覆盖，保留用户修改）
        saveResourceQuietly(plugin, "language/" + LANGUAGE_ZH_CN + ".yml");
        saveResourceQuietly(plugin, "language/" + LANGUAGE_EN_US + ".yml");
        // 2. 注册语言源：language 文件夹按 <folder>/<语言>.yml 约定取对应语言文件
        File folder = new File(plugin.getDataFolder(), "language");
        String dir = folder.getAbsolutePath();
        I18n.registerLanguageSource(Platforms.getOrNull(), SOURCE_NAME, SOURCE_DESC, LANGUAGE_ZH_CN, dir);
        I18n.registerLanguageSource(Platforms.getOrNull(), SOURCE_NAME, SOURCE_DESC, LANGUAGE_EN_US, dir);
    }

    /**
     * 释放 jar 内语言资源：jar 中不存在该资源时静默跳过，不阻断启用流程。
     *
     * @param plugin   主类
     * @param resource jar 内资源路径（如 {@code language/en_us.yml}）
     */
    private static void saveResourceQuietly(JavaPlugin plugin, String resource) {
        try {
            plugin.saveResource(resource, false);
        } catch (IllegalArgumentException e) {
            // jar 内无该资源（异常情况）：跳过释放，后续注册仍可用已存在的文件
        }
    }

    /**
     * 取翻译文本（默认作用域，key 须带 {@code soyspay.} 前缀）；未命中回退 fallback。
     *
     * @param key      i18n 键（如 {@code soyspay.err.order-not-found}）
     * @param fallback 回退文本（内联中文原文，未命中/语言包未加载时使用）
     * @param args     {@code {0} {1}...} 占位符参数
     */
    public static String t(String key, String fallback, Object... args) {
        return I18n.t(key, fallback, args);
    }
}
