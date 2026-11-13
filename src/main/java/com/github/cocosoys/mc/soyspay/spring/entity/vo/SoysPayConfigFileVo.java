package com.github.cocosoys.mc.soyspay.spring.entity.vo;

/**
 * 配置文件清单行 VO（枚举 {@code SoysPayConfigFile} 的对外投影）。
 */
public class SoysPayConfigFileVo {

    private String id;
    private String name;
    private String file;
    private String desc;

    public SoysPayConfigFileVo() {
    }

    public SoysPayConfigFileVo(String id, String name, String file, String desc) {
        this.id = id;
        this.name = name;
        this.file = file;
        this.desc = desc;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getFile() {
        return file;
    }

    public void setFile(String file) {
        this.file = file;
    }

    public String getDesc() {
        return desc;
    }

    public void setDesc(String desc) {
        this.desc = desc;
    }
}
