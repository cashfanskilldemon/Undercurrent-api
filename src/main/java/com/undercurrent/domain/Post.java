package com.undercurrent.domain;

import lombok.Data;

import java.time.LocalDateTime;

/** 讨论帖 */
@Data
public class Post {
    private Long id;
    private Long authorId;
    private Integer channelId;
    /** 所属模块：home 主页动态 / discussion 讨论话题 */
    private String entryType;
    private String body;
    private Integer likesCount;
    private Integer repostsCount;
    private Integer repliesCount;
    private Boolean pinned;
    private String attachmentKind;
    private Long attachmentTrackId;
    private String image;
    /** 全部配图文件名，逗号分隔（首图与 image 一致） */
    private String images;
    /** 全部视频文件名，逗号分隔（前端按媒体顺序混合传，后端按 /post-videos/ 前缀拆出） */
    private String videos;
    private Long quotedPostId;
    private Long musicTrackId;
    private String place;
    /** 可见范围：public 公开 / followers 粉丝 / mutual 互关 / private 私密 / blocked 屏蔽 */
    private String visibility;
    /** 合作者用户 id，逗号分隔 */
    private String collaborators;
    /** 不可见名单用户 id，逗号分隔（这些人看不到帖子） */
    private String hiddenFrom;
    /** 是否添加 AI 生成内容标识 */
    private Boolean aiLabel;
    /** 定时发布时间，空表示立即发布 */
    private LocalDateTime scheduledAt;
    /** 隐藏获赞数与浏览量（仅作者可见） */
    private Boolean hideCounts;
    /** 关闭评论 */
    private Boolean commentsDisabled;
    /** 谁能回复和引用：anyone / followers / following / mentioned */
    private String replyScope;
    /** 分享到 Threads */
    private Boolean shareThreads;
    /** 自动分享到 Threads */
    private Boolean autoThreads;
    /** 无障碍替代文本 */
    private String altText;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
