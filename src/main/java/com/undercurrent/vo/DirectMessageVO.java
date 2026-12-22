package com.undercurrent.vo;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class DirectMessageVO {
    private Long id;
    private Long conversationId;
    private Long senderId;
    private String content;
    private String msgType;
    private String mediaUrl;
    private Long trackId;
    private PostVO.TrackBrief track;
    private boolean read;
    private LocalDateTime createdAt;
}
