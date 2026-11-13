package com.github.cocosoys.mc.soyspay.spring.service;

import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;

import java.util.Map;

/**
 * 插件配置文件读写服务（数据驱动：事实源为 {@code SoysPayConfigFile} 枚举）。
 */
public interface SoysPayConfigService {

    /** 配置文件清单（遍历枚举）。 */
    AjaxResult list();

    /** 读取指定配置文件，返回嵌套 Map（{@code AjaxResult.data}）。 */
    AjaxResult load(String fileId);

    /** 行级合并写回指定配置文件（保留注释），并触发热重载。 */
    AjaxResult save(String fileId, Map<String, Object> data);
}
