package com.undercurrent.dto;

import lombok.Data;

/** 通用图片上传：base64 data URL，kind 决定落盘目录（post / sticker） */
@Data
public class UploadImageRequest {
    private String data;
    private String name;
}
