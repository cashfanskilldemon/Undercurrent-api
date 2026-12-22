package com.undercurrent.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 作品时间轴评论出参 */
@Data
public class TrackCommentVO {
    private Long id;
    private Long trackId;
    private UserVO user;
    /** 评论所在秒数，NULL 表示普通评论 */
    private Integer atSec;
    private String body;
    private LocalDateTime createdAt;
}
