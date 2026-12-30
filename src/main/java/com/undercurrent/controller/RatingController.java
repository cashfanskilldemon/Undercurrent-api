package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.service.RatingService;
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

/** 讨论区评分榜接口：歌手榜、歌曲榜（站内 + 网易云/Spotify 搜索自动入库）、-10~+10 评分、评论区 */
@RestController
@RequestMapping("/api/ratings")
@RequiredArgsConstructor
public class RatingController {

    private final RatingService ratingService;

    @GetMapping("/artists")
    public ApiResponse<Map<String, Object>> artists(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "desc") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(ratingService.listArtists(q, sort, page, size, userId));
    }

    @GetMapping("/tracks")
    public ApiResponse<Map<String, Object>> tracks(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "desc") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(ratingService.listTracks(q, sort, page, size, userId));
    }

    @GetMapping("/mine")
    public ApiResponse<Map<String, Object>> mine(
            @RequestParam(defaultValue = "10") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(ratingService.myRatings(userId, limit));
    }

    @GetMapping("/{type}/{id}")
    public ApiResponse<Map<String, Object>> detail(
            @PathVariable String type,
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(ratingService.detail(type, id, userId));
    }

    @PutMapping("/{type}/{id}")
    public ApiResponse<Map<String, Object>> vote(
            @PathVariable String type,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        Integer score = null;
        Object raw = body == null ? null : body.get("score");
        if (raw instanceof Number num) score = num.intValue();
        else if (raw instanceof String s && !s.isBlank()) {
            try { score = Integer.parseInt(s.trim()); } catch (NumberFormatException ignored) {}
        }
        return ApiResponse.ok(ratingService.vote(type, id, score, userId));
    }

    @DeleteMapping("/{type}/{id}")
    public ApiResponse<Map<String, Object>> removeVote(
            @PathVariable String type,
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(ratingService.removeVote(type, id, userId));
    }

    @GetMapping("/{type}/{id}/comments")
    public ApiResponse<List<Map<String, Object>>> comments(
            @PathVariable String type,
            @PathVariable Long id,
            @RequestParam(defaultValue = "hot") String sort,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(ratingService.listComments(type, id, sort, userId));
    }

    @PostMapping("/{type}/{id}/comments")
    public ApiResponse<Map<String, Object>> addComment(
            @PathVariable String type,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        String text = body == null || body.get("body") == null ? null : String.valueOf(body.get("body"));
        Long parentId = null;
        Object rawParent = body == null ? null : body.get("parentId");
        if (rawParent instanceof Number num) parentId = num.longValue();
        return ApiResponse.ok(ratingService.addComment(type, id, text, parentId, userId));
    }

    @PostMapping("/comments/{commentId}/like")
    public ApiResponse<Map<String, Object>> toggleCommentLike(
            @PathVariable Long commentId,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(ratingService.toggleCommentLike(commentId, userId));
    }

    @DeleteMapping("/comments/{commentId}")
    public ApiResponse<Void> deleteComment(
            @PathVariable Long commentId,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        ratingService.deleteComment(commentId, userId);
        return ApiResponse.ok(null);
    }
}
