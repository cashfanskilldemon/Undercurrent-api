package com.undercurrent.domain;

import lombok.Data;

import java.time.LocalDateTime;

/** 用户：音乐人 / 制作人 / 插件作者 / 听众统一一张表，靠 role 区分 */
@Data
public class User {
    private Long id;
    private String handle;
    /** 手机号，手机号注册才有；登录时可用手机号代替账号 */
    private String phone;
    /** 邮箱，注册与找回密码使用 */
    private String email;
    private String nickname;
    private Integer avatarHue;
    /** 头像图片路径，如 /avatars/11.jpg；null 表示用 avatar_hue 色块占位 */
    private String avatar;
    /** 主页背景图路径，如 /banners/11.jpg；null 表示无背景 */
    private String banner;
    private String city;
    private String role;
    /** 年龄段：18 岁以下 / 18-24 / 25-30 / 31-40 / 40 岁以上（现也存准确年龄） */
    private String ageGroup;
    /** 性别：男 / 女 / 其他 / 保密 */
    private String gender;
    private String bio;
    private Integer followersCount;
    private Integer followingCount;
    private Boolean verified;
    /** PBKDF2 哈希，格式 pbkdf2$迭代$盐$哈希；不参与任何出参序列化 */
    private String passwordHash;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    /** 完成/跳过注册引导的时间，null 表示还没走过引导 */
    private LocalDateTime onboardedAt;
}
