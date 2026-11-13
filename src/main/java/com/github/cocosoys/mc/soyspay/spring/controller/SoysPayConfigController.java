package com.github.cocosoys.mc.soyspay.spring.controller;

import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiName;
import com.github.cocosoys.mc.soyshttpovermc.annotations.ApiPermission;
import com.github.cocosoys.mc.soyshttpovermc.annotations.GetMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.PostMapping;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestBody;
import com.github.cocosoys.mc.soyshttpovermc.annotations.RequestParam;
import com.github.cocosoys.mc.soyshttpovermc.util.AjaxResult;
import com.github.cocosoys.mc.soyspay.spring.service.SoysPayConfigService;

import java.util.Map;

/**
 * 配置文件端点（控制器层：只做注解映射与委托）。
 *
 * <p>端点全部 {@code @ApiPermission}，权限节点命名空间 {@code soyspay.erp.config.*}。
 * 路径前缀由 {@code SoysPayExpansion#buildControllers()} 统一拼 {@code /api/plugins/SOYSPay}。</p>
 */
public class SoysPayConfigController {

    private final SoysPayConfigService configService;

    public SoysPayConfigController(SoysPayConfigService configService) {
        this.configService = configService;
    }

    @ApiName("配置文件清单")
    @ApiPermission("soyspay.erp.config.list")
    @GetMapping("/erp/config/files")
    public AjaxResult files() {
        return configService.list();
    }

    @ApiName("配置文件读取")
    @ApiPermission("soyspay.erp.config.query")
    @GetMapping("/erp/config/load")
    public AjaxResult load(@RequestParam(name = "file", required = true) String file) {
        return configService.load(file);
    }

    @ApiName("配置文件保存")
    @ApiPermission("soyspay.erp.config.edit")
    @PostMapping("/erp/config/save")
    public AjaxResult save(@RequestParam(name = "file", required = true) String file,
                           @RequestBody Map<String, Object> data) {
        return configService.save(file, data);
    }
}
