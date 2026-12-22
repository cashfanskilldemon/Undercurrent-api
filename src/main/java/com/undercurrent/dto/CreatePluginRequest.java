package com.undercurrent.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/** 上传插件请求（字段对应 plugin 表） */
@Data
public class CreatePluginRequest {

    @NotBlank(message = "插件名称不能为空")
    @Size(max = 80, message = "插件名称最多 80 字")
    private String name;

    /** 分类中文名：合成器 / 效果器 / 鼓机 / 采样包 / 预设包，可空 */
    @Size(max = 30, message = "分类最多 30 字")
    private String category;

    /** 价格，0 表示免费 */
    @DecimalMin(value = "0", message = "价格不能为负")
    private BigDecimal price;

    /** 一句话简介 */
    @Size(max = 120, message = "简介最多 120 字")
    private String tagline;

    /** 封面图路径，由 POST /api/plugins/upload-cover 返回 */
    @Size(max = 160)
    private String cover;

    /** 多张预览图路径列表（第一张作为封面） */
    @Size(max = 9, message = "图片最多 9 张")
    private List<String> covers;

    /** 插件包/安装包路径，由 POST /api/plugins/upload-file 返回 */
    @Size(max = 200)
    private String filePath;

    /** 原始文件名 */
    @Size(max = 120)
    private String fileName;

    /** 详细描述 */
    @Size(max = 2000, message = "描述最多 2000 字")
    private String description;

    /** 支持格式：VST3 / AU / CLAP / VST2 / AAX 等 */
    @Size(max = 8, message = "格式最多 8 个")
    private List<String> formats;

    /** 支持系统：Windows / macOS / Linux */
    @Size(max = 3, message = "系统最多 3 个")
    private List<String> os;

    /** 版本号，如 1.0.0 */
    @Size(max = 20, message = "版本最多 20 字")
    private String version;

    /** 文件体积展示文本，如 18.6 MB */
    @Size(max = 20, message = "大小最多 20 字")
    private String fileSize;

    /** 封面色相 0-360，默认 0 */
    private Integer hue;

    /** 封面图形旋钮数量 0-8 */
    private Integer knobs;
}
