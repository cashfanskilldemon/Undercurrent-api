package com.undercurrent.vo;

import lombok.Data;

import java.time.LocalDateTime;

/** 收藏夹分类出参 */
@Data
public class SaveFolderVO {
    private Long id;
    private String name;
    private Integer count;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
