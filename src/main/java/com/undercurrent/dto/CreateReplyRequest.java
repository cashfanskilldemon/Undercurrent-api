package com.undercurrent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 发帖回复入参 */
@Data
public class CreateReplyRequest {

    @NotBlank(message = "回复内容不能为空")
    @Size(max = 1000, message = "回复最多 1000 字")
    private String body;

    /** 楼中楼父回复 id，可为空 */
    private Long parentId;
}
