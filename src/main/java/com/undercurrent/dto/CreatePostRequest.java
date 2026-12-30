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

    /** 所属模块：home 主页动态（默认）/ discussion 讨论话题 */
    private String entryType;

    /** 配文可留空（有图/视频即可发布），最多 5000 字 */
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

    /** 可见范围：public 公开 / followers 粉丝 / mutual 互关 / private 私密 / blocked 屏蔽，默认 public */
    private String visibility;

    /** 合作者用户 id */
    @Size(max = 10, message = "最多 10 位合作者")
    private List<Long> collaborators;

    /** 不可见名单：这些用户看不到这篇帖子 */
    @Size(max = 200, message = "不可见名单最多 200 人")
    private List<Long> hiddenFrom;

    /** 是否添加 AI 生成内容标识 */
    private Boolean aiLabel;

    /** 定时发布时间：yyyy-MM-ddTHH:mm 或 ISO 格式，空表示立即发布 */
    private String scheduledAt;

    /** 隐藏获赞数与浏览量（仅作者可见） */
    private Boolean hideCounts;

    /** 关闭评论 */
    private Boolean commentsDisabled;

    /** 谁能回复和引用：anyone / followers / following / mentioned */
    private String replyScope;

    /** 分享到 Threads，默认 true */
    private Boolean shareThreads;

    /** 自动分享到 Threads */
    private Boolean autoThreads;

    /** 图片无障碍替代文本 */
    private String altText;

    /** 投票（一个帖子最多一个） */
    private CreatePollRequest poll;
}
