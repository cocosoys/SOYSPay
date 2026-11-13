package com.github.cocosoys.mc.soyspay.spring.entity.vo;

/**
 * 配置保存返回 VO。字段名 {@code tip} 必须与前端 {@code configPage.js} 消费的
 * {@code res.data.tip} 对齐，否则保存提示不会弹出。
 */
public class SoysPayConfigSaveVo {

    private String file;
    private String tip;

    public SoysPayConfigSaveVo() {
    }

    public static SoysPayConfigSaveVo of(String file, String tip) {
        SoysPayConfigSaveVo v = new SoysPayConfigSaveVo();
        v.file = file;
        v.tip = tip;
        return v;
    }

    public String getFile() {
        return file;
    }

    public void setFile(String file) {
        this.file = file;
    }

    public String getTip() {
        return tip;
    }

    public void setTip(String tip) {
        this.tip = tip;
    }
}
