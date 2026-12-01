package com.undercurrent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** 发帖请求 */
@Data
public class CreatePostRequest {

    @NotBlank(message = "频道不能为空")
    private String channel;

    @NotBlank(message = "正文不能为空")
    @Size(max = 5000, message = "正文最多 5000 字")
    private String body;

    @Size(max = 5, message = "最多 5 个标签")
    private List<String> tags;

    /** track / plugin，可为空 */
    private String attachmentKind;

    private Long attachmentTrackId;

    /** 配图文件名，对应前端 /img/xxx，可为空 */
    private String image;

    /** 全部配图文件名（多图发帖），逗号由后端拼接；为空时退化用 image，最多 9 张 */
    @Size(max = 9, message = "最多上传 9 张图片")
    private List<String> images;

    /** 引用的帖子 id */
    private Long quotedPostId;

    /** 附带音乐的 track id */
    private Long musicTrackId;

    /** 发帖地点 */
    private String place;

    /** 投票（一个帖子最多一个） */
    private CreatePollRequest poll;
}
