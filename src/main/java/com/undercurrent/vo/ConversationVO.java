package com.undercurrent.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ConversationVO {
    private Long id;
    private UserVO peer;
    private String lastMessage;
    private Long lastSenderId;
    private LocalDateTime lastMessageAt;
    private int unreadCount;
    @JsonProperty("iFollow")
    private boolean iFollow;
    private boolean peerFollowsMe;
    private boolean mutualFollow;
    /** 非互关且对方尚未回复时剩余可发条数（0..3），无限制时为 null */
    private Integer remainingFreeMessages;
}
