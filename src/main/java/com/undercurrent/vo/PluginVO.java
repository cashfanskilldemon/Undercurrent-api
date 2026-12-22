package com.undercurrent.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 插件 */
@Data
public class PluginVO {
    private Long id;
    private String name;
    private UserVO maker;
    private String category;
    private BigDecimal price;
    private BigDecimal rating;
    private Integer reviews;
    private Integer downloads;
    private List<String> formats;
    private List<String> os;
    private String version;
    private String size;
    private Integer hue;
    private Integer knobs;
    private String tagline;
    /** 封面图路径 /plugin-covers/xxx.jpg */
    private String cover;
    /** 多张预览图路径列表（首图与 cover 一致） */
    private List<String> covers;
    /** 插件包/安装包路径 /plugin-files/xxx.zip */
    private String filePath;
    /** 下载时展示的原始文件名 */
    private String fileName;
    private String description;
    private LocalDateTime updatedAt;
}
