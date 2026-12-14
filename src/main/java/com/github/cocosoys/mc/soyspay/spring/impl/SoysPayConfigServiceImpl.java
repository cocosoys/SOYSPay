package com.github.cocosoys.mc.soyspay.spring.impl;

import com.github.cocosoys.mc.soyshttpovermc.platform.PlatformYaml;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyshttpovermc.util.ConfigUtil;
import com.github.cocosoys.mc.soyspay.channel.ConfigYamlWriter;
import com.github.cocosoys.mc.soyspay.i18n.SoysPayI18n;
import com.github.cocosoys.mc.soyspay.spring.entity.SoysPayConfigFile;
import com.github.cocosoys.mc.soyspay.spring.entity.vo.SoysPayConfigFileVo;
import com.github.cocosoys.mc.soyspay.spring.entity.vo.SoysPayConfigSaveVo;
import com.github.cocosoys.mc.soyspay.spring.service.SoysPayConfigService;
import com.github.cocosoys.mc.soyspay.SoysPayExpansion;

import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 配置文件读写实现。
 *
 * <p>构造器注入 owner 扩展（{@link SoysPayExpansion}），文件按
 * {@code owner.getDataFolder()} 解析，<b>不写死任何插件名</b>；
 * 所有方法 {@code try/catch(Throwable)}，异常转成 {@code AjaxResult.error}，
 * 不让堆栈穿透到 HTTP 层。</p>
 *
 * <p>读取走平台 {@link PlatformYaml} + {@link ConfigUtil}；写回走
 * {@link ConfigYamlWriter}（行级保留注释合并）；保存后调用
 * {@link SoysPayExpansion#reloadConfig()} 热重载生效。</p>
 */
public class SoysPayConfigServiceImpl implements SoysPayConfigService {

    private final SoysPayExpansion expansion;

    public SoysPayConfigServiceImpl(SoysPayExpansion expansion) {
        this.expansion = expansion;
    }

    @Override
    public AjaxResult list() {
        try {
            List<SoysPayConfigFileVo> list = new ArrayList<SoysPayConfigFileVo>();
            for (SoysPayConfigFile f : SoysPayConfigFile.values()) {
                list.add(new SoysPayConfigFileVo(f.getId(), f.getName(), f.getFile(), f.getDesc()));
            }
            return AjaxResult.success(list);
        } catch (Throwable t) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.config-files-read",
                    "配置文件清单读取失败: {0}", t.getMessage()));
        }
    }

    @Override
    public AjaxResult load(String fileId) {
        try {
            SoysPayConfigFile f = SoysPayConfigFile.byId(fileId);
            if (f == null) {
                return AjaxResult.error(SoysPayI18n.t("soyspay.err.config-unknown",
                        "未知配置文件: {0}", fileId));
            }
            Plugin owner = expansion.getOwner();
            if (owner == null) {
                return AjaxResult.error(SoysPayI18n.t("soyspay.err.not-ready", "插件尚未就绪"));
            }
            File file = new File(owner.getDataFolder(), f.getFile());
            if (!file.isFile()) {
                return AjaxResult.error(SoysPayI18n.t("soyspay.err.config-file-missing",
                        "配置文件不存在，请先启动一次插件生成默认配置: {0}", file.getPath()));
            }
            // 密钥字段脱敏：不下发明文；写回时留空由 ConfigYamlWriter 判定为「不修改」
            return AjaxResult.success(maskSecrets(ConfigUtil.toMap(PlatformYaml.load(file))));
        } catch (Throwable t) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.config-load",
                    "配置文件读取失败: {0}", t.getMessage()));
        }
    }

    @Override
    public AjaxResult save(String fileId, Map<String, Object> data) {
        try {
            SoysPayConfigFile f = SoysPayConfigFile.byId(fileId);
            if (f == null) {
                return AjaxResult.error(SoysPayI18n.t("soyspay.err.config-unknown",
                        "未知配置文件: {0}", fileId));
            }
            if (data == null) {
                return AjaxResult.error(SoysPayI18n.t("soyspay.err.config-empty", "配置内容为空"));
            }
            Plugin owner = expansion.getOwner();
            if (owner == null) {
                return AjaxResult.error(SoysPayI18n.t("soyspay.err.not-ready", "插件尚未就绪"));
            }
            File file = new File(owner.getDataFolder(), f.getFile());
            ConfigYamlWriter.ofFile(file).merge(data);
            // 写回成功后热重载（notify 回调地址 / 订单有效期 / 渠道）
            expansion.reloadConfig();
            return AjaxResult.success(SoysPayConfigSaveVo.of(f.getFile(),
                    SoysPayI18n.t("soyspay.ok.config-saved",
                            "已保存并热重载生效（notify 回调地址、订单有效期、渠道配置已应用）。"
                                    + "如涉及插件级开关，建议重启服务器确保完全生效。")));
        } catch (Throwable t) {
            return AjaxResult.error(SoysPayI18n.t("soyspay.err.config-save",
                    "配置文件保存失败: {0}", t.getMessage()));
        }
    }

    /**
     * 递归复制并脱敏敏感字段（不改动 ConfigUtil.toMap 返回的原 Map，避免不可变 Map 抛异常）。
     * 脱敏为空串后，前端「密钥留空 = 不修改」的语义由 {@link ConfigYamlWriter} 在写回时兑现。
     */
    @SuppressWarnings("unchecked")
    private static Map<String, Object> maskSecrets(Map<String, Object> src) {
        if (src == null) {
            return null;
        }
        Map<String, Object> out = new LinkedHashMap<String, Object>();
        for (Map.Entry<String, Object> e : src.entrySet()) {
            Object v = e.getValue();
            if (v instanceof Map) {
                out.put(e.getKey(), maskSecrets((Map<String, Object>) v));
            } else if (ConfigYamlWriter.isSecretKey(e.getKey())) {
                out.put(e.getKey(), "");
            } else {
                out.put(e.getKey(), v);
            }
        }
        return out;
    }
}
