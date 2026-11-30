package com.undercurrent.domain;

import lombok.Data;
import java.time.LocalDateTime;

/** 公共表情包 */
@Data
public class Sticker {
    private Long id;
    private Long uploaderId;
    private String name;
    private String image;
    private LocalDateTime createdAt;
}
