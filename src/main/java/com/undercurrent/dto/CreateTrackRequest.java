package com.undercurrent.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 上传作品请求（支持音频文件与封面上传） */
@Data
public class CreateTrackRequest {

    @NotBlank(message = "作品名不能为空")
    @Size(max = 120, message = "作品名最多 120 字")
    private String title;

    /** 流派名称，如 Boom Bap；不存在则按未分类处理 */
    private String genre;

    @Min(value = 40, message = "BPM 至少 40")
    @Max(value = 220, message = "BPM 最多 220")
    private Integer bpm = 90;

    private String musicalKey;

    @Min(value = 0)
    @Max(value = 36000)
    private Integer durationSec;

    @Size(max = 500, message = "简介最多 500 字")
    private String blurb;

    @Size(max = 10000, message = "歌词最多 10000 字")
    private String lyrics;

    /** 封面文件名或 /track-covers/xxx */
    @Size(max = 200)
    private String cover;

    /** 音频文件路径 /track-audio/xxx */
    @Size(max = 200)
    private String audioPath;

    /** 原始音频文件名 */
    @Size(max = 120)
    private String audioName;

    private List<String> tags;
}
