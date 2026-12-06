package com.undercurrent.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateStoryRequest {
    @Size(max = 40, message = "名称最多 40 字")
    private String title;

    @NotBlank(message = "请选择图片或视频")
    @Size(max = 500, message = "媒体路径过长")
    private String mediaUrl;

    private String mediaKind;

    @Size(max = 280, message = "配文最多 280 字")
    private String caption;
}
