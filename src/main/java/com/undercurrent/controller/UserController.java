package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.dto.UpdateProfileRequest;
import com.undercurrent.dto.UserLinkRequest;
import com.undercurrent.service.UserService;
import com.undercurrent.vo.UserLinkVO;
import com.undercurrent.vo.UserProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /** 发现页推荐关注 / 艺人搜索 */
    @GetMapping("/suggested")
    public ApiResponse<List<UserProfileVO>> suggested(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "12") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.suggested(userId, q, limit));
    }

    /** 粉丝列表 */
    @GetMapping("/{id}/followers")
    public ApiResponse<List<UserProfileVO>> followers(
            @PathVariable Long id,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "50") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.followers(id, userId, q, limit));
    }

    /** 关注列表 */
    @GetMapping("/{id}/following")
    public ApiResponse<List<UserProfileVO>> following(
            @PathVariable Long id,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "50") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.following(id, userId, q, limit));
    }

    /** 推荐关注：按与当前用户喜欢的风格 / 艺人重叠度排序 */
    @GetMapping("/recommended")
    public ApiResponse<List<UserProfileVO>> recommended(
            @RequestParam(defaultValue = "6") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.recommended(userId, limit));
    }

    /** 合作者 / 不可见名单候选：最近聊天优先，其次我关注的，再按粉丝数 */
    @GetMapping("/collaborators")
    public ApiResponse<List<UserProfileVO>> collaborators(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "24") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.collaborators(userId, q, limit));
    }

    @GetMapping("/{id}")
    public ApiResponse<UserProfileVO> detail(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.detail(id, userId));
    }

    /** 由 handle 查资料，对应前端 /u/:handle */
    @GetMapping("/by-handle/{handle}")
    public ApiResponse<UserProfileVO> byHandle(
            @PathVariable String handle,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.byHandle(handle, userId));
    }

    /** 上传头像（JSON base64，仅本人） */
    @PostMapping("/{id}/avatar")
    public ApiResponse<UserProfileVO> uploadAvatar(
            @PathVariable Long id,
            @RequestBody com.undercurrent.dto.AvatarUploadRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.uploadAvatar(id, req, userId));
    }

    /** 移除头像，回退到色块占位 */
    @DeleteMapping("/{id}/avatar")
    public ApiResponse<UserProfileVO> removeAvatar(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.removeAvatar(id, userId));
    }

    /** 上传主页背景图（JSON base64，仅本人） */
    @PostMapping("/{id}/banner")
    public ApiResponse<UserProfileVO> uploadBanner(
            @PathVariable Long id,
            @RequestBody com.undercurrent.dto.AvatarUploadRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.uploadBanner(id, req, userId));
    }

    /** 移除主页背景图 */
    @DeleteMapping("/{id}/banner")
    public ApiResponse<UserProfileVO> removeBanner(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.removeBanner(id, userId));
    }

    /** 编辑自己的资料：昵称 / 简介 / 城市（仅本人） */
    @PutMapping("/{id}")
    public ApiResponse<UserProfileVO> update(
            @PathVariable Long id,
            @RequestBody UpdateProfileRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.updateProfile(id, req, userId));
    }

    /** 个人主页链接：本人可查看 / 添加 / 删除 */
    @GetMapping("/{id}/links")
    public ApiResponse<List<UserLinkVO>> links(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.listLinks(id, userId));
    }

    @PostMapping("/{id}/links")
    public ApiResponse<UserLinkVO> addLink(
            @PathVariable Long id,
            @RequestBody UserLinkRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.addLink(id, req, userId));
    }

    @DeleteMapping("/{id}/links/{linkId}")
    public ApiResponse<Map<String, Object>> removeLink(
            @PathVariable Long id,
            @PathVariable Long linkId,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        userService.removeLink(id, linkId, userId);
        return ApiResponse.ok(Map.of());
    }

    @PostMapping("/{id}/follow")
    public ApiResponse<Map<String, Object>> follow(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.toggleFollow(id, userId));
    }

    /** 黑名单列表 */
    @GetMapping("/blocks")
    public ApiResponse<List<UserProfileVO>> blocks(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.listBlocked(userId));
    }

    @PostMapping("/{id}/block")
    public ApiResponse<Map<String, Object>> block(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.blockUser(id, userId));
    }

    @DeleteMapping("/{id}/block")
    public ApiResponse<Map<String, Object>> unblock(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.unblockUser(id, userId));
    }

    @PostMapping("/{id}/mute")
    public ApiResponse<Map<String, Object>> mute(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.muteUser(id, userId));
    }

    @DeleteMapping("/{id}/mute")
    public ApiResponse<Map<String, Object>> unmute(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.unmuteUser(id, userId));
    }

    /** 通知偏好 */
    @GetMapping("/me/preferences")
    public ApiResponse<Map<String, Boolean>> getPreferences(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.getNotifyPrefs(userId));
    }

    @PutMapping("/me/preferences")
    public ApiResponse<Map<String, Boolean>> updatePreferences(
            @RequestBody Map<String, Boolean> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(userService.updateNotifyPrefs(userId, body));
    }

    /** 注销账号（需校验当前密码） */
    @DeleteMapping("/me")
    public ApiResponse<Map<String, Object>> deactivate(
            @RequestBody Map<String, String> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        userService.deactivateAccount(userId, body == null ? null : body.get("password"));
        return ApiResponse.ok(Map.of("ok", true));
    }
}
