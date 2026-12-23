package com.undercurrent.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 作品时间轴评论出参 */
@Data
public class TrackCommentVO {
    private Long id;
    private Long trackId;
    private Long parentId;
    private UserVO user;
    /** 评论所在秒数，NULL 表示普通评论 */
    private Integer atSec;
    private String body;
    private int likesCount;
    private int dislikesCount;
    /** 当前用户的反应：like | dislike | null */
    private String myReaction;
    private LocalDateTime createdAt;
}
