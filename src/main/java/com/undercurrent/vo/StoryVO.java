package com.undercurrent.vo;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class StoryVO {
    private Long id;
    private Long userId;
    private String title;
    private String mediaUrl;
    private String mediaKind;
    private String caption;
    private LocalDateTime createdAt;
    private UserVO author;
}
