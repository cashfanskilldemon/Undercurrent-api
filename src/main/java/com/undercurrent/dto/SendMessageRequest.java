package com.undercurrent.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SendMessageRequest {
    @Size(max = 1000, message = "消息最多 1000 字")
    private String content;
    /** text | image | sticker | track | post */
    private String msgType;
    private String mediaUrl;
    private Long trackId;
    private Long postId;
}
