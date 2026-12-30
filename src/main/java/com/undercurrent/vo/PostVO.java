package com.undercurrent.vo;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 讨论列表 / 详情 */
@Data
public class PostVO {

    private Long id;
    private UserVO author;
    private String channel;
    /** 所属模块：home 主页动态 / discussion 讨论话题 */
    private String entryType;
    private String body;
    private List<String> tags;
    private Integer likes;
    private Integer reposts;
    private Integer repliesCount;
    private Boolean pinned;
    private Attachment attachment;
    /** 配图文件名，对应前端 /img/xxx */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String image;
    /** 全部配图（多图发帖），单图时与 image 同值 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> images;
    /** 全部视频（发帖带视频时），对应前端 /post-videos/xxx */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> videos;
    /** 引用的帖子（列表带摘要，详情带完整） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private QuotedPost quotedPost;
    /** 附带音乐的 track id（详情里 track 信息在 attachment 里） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long musicTrackId;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String place;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Long pollId;
    /** 可见范围：public 公开 / followers 粉丝 / mutual 互关 / private 私密 / blocked 屏蔽 */
    private String visibility;
    /** 合作者用户 id */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> collaborators;
    /** 不可见名单用户 id */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<String> hiddenFrom;
    private Boolean aiLabel;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private LocalDateTime scheduledAt;
    private Boolean hideCounts;
    private Boolean commentsDisabled;
    private String replyScope;
    /** 详情接口返回：当前用户无法回复的原因（null 表示可回复） */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String replyBlockedReason;
    private Boolean shareThreads;
    private Boolean autoThreads;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String altText;
    private LocalDateTime createdAt;
    /** 当前登录用户是否点过赞 / 收藏，未登录恒为 false */
    private Boolean liked;
    private Boolean saved;
    private Boolean restricted;
    private Boolean authorMuted;
    /** 详情接口才带，列表为空 */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private List<ReplyVO> replies;

    @Data
    public static class Attachment {
        private String kind;
        private Long trackId;
        private TrackBrief track;
    }

    @Data
    public static class TrackBrief {
        private Long id;
        private String title;
        private String cover;
        private Integer durationSec;
        private Integer bpm;
    }

    /** 引用帖子的摘要 */
    @Data
    public static class QuotedPost {
        private Long id;
        private String authorName;
        private String authorHandle;
        private String body;
    }
}
