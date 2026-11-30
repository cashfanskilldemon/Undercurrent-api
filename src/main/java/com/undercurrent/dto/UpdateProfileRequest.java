package com.undercurrent.dto;

import lombok.Data;

/** 个人主页“编辑主页”：只允许改账号（handle）、昵称、简介、城市 */
@Data
public class UpdateProfileRequest {
    /** 账号：3-20 位字母、数字、下划线或点；不改就不传 */
    private String handle;
    private String nickname;
    private String bio;
    private String city;
}
