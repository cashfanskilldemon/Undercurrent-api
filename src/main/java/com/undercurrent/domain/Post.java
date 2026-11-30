package com.undercurrent.domain;

import lombok.Data;

import java.time.LocalDateTime;

/** 讨论帖 */
@Data
public class Post {
    private Long id;
    private Long authorId;
    private Integer channelId;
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
    private Long quotedPostId;
    private Long musicTrackId;
    private String place;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
