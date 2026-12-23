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
    private UserVO trackArtist;
    private Long postId;
    private PostBrief post;
    private boolean read;
    private LocalDateTime createdAt;

    @Data
    public static class PostBrief {
        private Long id;
        private String authorName;
        private String authorHandle;
        private String authorAvatar;
        private Integer authorHue;
        private String body;
        private String image;
        private String channel;
    }
}
