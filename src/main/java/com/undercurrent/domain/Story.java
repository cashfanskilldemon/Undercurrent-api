package com.undercurrent.domain;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class Story {
    private Long id;
    private Long userId;
    private String title;
    private String mediaUrl;
    private String mediaKind;
    private String caption;
    private LocalDateTime createdAt;
}
