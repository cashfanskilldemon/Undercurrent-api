package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.dto.CreateStoryRequest;
import com.undercurrent.service.StoryService;
import com.undercurrent.vo.StoryVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stories")
@RequiredArgsConstructor
public class StoryController {

    private final StoryService storyService;

    @GetMapping
    public ApiResponse<List<StoryVO>> list(
            @RequestParam(required = false) Long userId,
            @RequestHeader(value = "X-User-Id", required = false) Long viewerId) {
        return ApiResponse.ok(storyService.listByUser(userId, viewerId));
    }

    @GetMapping("/feed")
    public ApiResponse<List<StoryVO>> feed(
            @RequestParam(defaultValue = "100") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long viewerId) {
        return ApiResponse.ok(storyService.listFeed(viewerId, limit));
    }

    @PostMapping
    public ApiResponse<StoryVO> create(
            @Valid @RequestBody CreateStoryRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(storyService.create(req, userId));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Map<String, Object>> delete(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        storyService.delete(id, userId);
        return ApiResponse.ok(Map.of());
    }
}
