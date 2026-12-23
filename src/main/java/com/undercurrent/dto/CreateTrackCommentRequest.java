package com.undercurrent.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 新增作品评论请求 */
@Data
public class CreateTrackCommentRequest {

    @NotBlank(message = "评论内容不能为空")
    @Size(max = 500, message = "评论最多 500 字")
    private String body;

    /** 可选时间轴秒数 */
    @Min(value = 0, message = "时间点不能为负")
    private Integer atSec;

    /** 可选父评论 id（楼中楼回复） */
    private Long parentId;
}
