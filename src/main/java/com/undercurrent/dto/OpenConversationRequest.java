package com.undercurrent.dto;

import lombok.Data;

@Data
public class OpenConversationRequest {
    private String handle;
    private Long peerId;
}
