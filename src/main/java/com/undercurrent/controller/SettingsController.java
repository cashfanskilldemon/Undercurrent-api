package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.common.BusinessException;
import com.undercurrent.mapper.CollectionMapper;
import com.undercurrent.mapper.PostMapper;
import com.undercurrent.mapper.ReportMapper;
import com.undercurrent.mapper.SaveFolderMapper;
import com.undercurrent.mapper.UserMapper;
import com.undercurrent.service.UserService;
import com.undercurrent.service.UserSettingsService;
import com.undercurrent.vo.PostVO;
import com.undercurrent.vo.UserProfileVO;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 设置中心接口：扩展偏好、不看他名单、限制记录、举报记录、真实活跃会话、关注申请、个人数据导出 */
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class SettingsController {

    private final UserSettingsService settingsService;
    private final UserMapper userMapper;
    private final UserService userService;
    private final PostMapper postMapper;
    private final ReportMapper reportMapper;
    private final CollectionMapper collectionMapper;
    private final SaveFolderMapper saveFolderMapper;

    @GetMapping("/me/settings")
    public ApiResponse<Map<String, Object>> getSettings(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        return ApiResponse.ok(settingsService.getSettingsForApi(userId));
    }

    @PutMapping("/me/settings")
    public ApiResponse<Map<String, Object>> updateSettings(
            @RequestBody(required = false) Map<String, Object> patch,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        return ApiResponse.ok(settingsService.update(userId, patch));
    }

    @GetMapping({"/me/mutes", "/mutes"})
    public ApiResponse<List<UserProfileVO>> listMutes(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        return ApiResponse.ok(userMapper.selectMutedUsers(userId));
    }

    @GetMapping("/me/restrictions")
    public ApiResponse<List<PostVO>> listRestrictions(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        return ApiResponse.ok(userMapper.selectRestrictedPosts(userId));
    }

    @GetMapping("/me/reports")
    public ApiResponse<List<Map<String, Object>>> listMyReports(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        return ApiResponse.ok(reportMapper.selectByReporter(userId));
    }

    @GetMapping("/me/sessions")
    public ApiResponse<List<Map<String, Object>>> listSessions(
            HttpServletRequest request,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        String currentTokenId = (String) request.getAttribute("uc.tokenId");
        return ApiResponse.ok(settingsService.listSessions(userId, currentTokenId));
    }

    @DeleteMapping("/me/sessions/{id}")
    public ApiResponse<Map<String, Object>> revokeSession(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        settingsService.revokeSession(userId, id);
        return ApiResponse.ok(Map.of("ok", true));
    }

    @GetMapping("/me/follow-requests")
    public ApiResponse<List<Map<String, Object>>> listFollowRequests(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        return ApiResponse.ok(settingsService.listFollowRequests(userId));
    }

    @PostMapping("/me/follow-requests/{requesterId}/approve")
    @Transactional
    public ApiResponse<Map<String, Object>> approveFollowRequest(
            @PathVariable Long requesterId,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        if (!settingsService.hasFollowRequest(requesterId, userId)) {
            throw BusinessException.notFound("关注申请");
        }
        settingsService.deleteFollowRequest(requesterId, userId);
        if (userMapper.insertFollow(requesterId, userId) > 0) {
            userMapper.addFollowerCount(userId, 1);
            userMapper.addFollowingCount(requesterId, 1);
        }
        return ApiResponse.ok(Map.of("ok", true));
    }

    @PostMapping("/me/follow-requests/{requesterId}/reject")
    public ApiResponse<Map<String, Object>> rejectFollowRequest(
            @PathVariable Long requesterId,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        settingsService.deleteFollowRequest(requesterId, userId);
        return ApiResponse.ok(Map.of("ok", true));
    }

    @GetMapping("/me/export")
    public ApiResponse<Map<String, Object>> exportMyData(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        requireUser(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("exportedAt", LocalDateTime.now().toString());
        out.put("profile", userMapper.selectProfile(userId, userId));
        out.put("links", userService.listLinks(userId, userId));
        out.put("posts", postMapper.selectList(null, null, null, null, userId, userId, false, 0, 200));
        out.put("following", userMapper.selectFollowing(userId, userId, null, 200));
        out.put("mutedUsers", userMapper.selectMutedUsers(userId));
        out.put("blockedUsers", userMapper.selectBlockedUsers(userId));
        out.put("restrictedPosts", userMapper.selectRestrictedPosts(userId));
        out.put("reports", reportMapper.selectByReporter(userId));
        out.put("saveFolders", saveFolderMapper.selectFolders(userId));
        out.put("collections", collectionMapper.selectList(null, userId, true, false, null, null, userId, 100));
        out.put("notifyPrefs", userService.getNotifyPrefs(userId));
        out.put("settings", settingsService.loadMerged(userId));
        return ApiResponse.ok(out);
    }

    private static void requireUser(Long userId) {
        if (userId == null) throw new BusinessException(401, "请先登录");
    }
}
