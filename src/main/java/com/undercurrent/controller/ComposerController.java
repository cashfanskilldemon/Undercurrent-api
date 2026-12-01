package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.domain.Sticker;
import com.undercurrent.dto.UploadImageRequest;
import com.undercurrent.dto.VoteRequest;
import com.undercurrent.service.ComposerService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 发帖工具栏：图片上传 / 公共表情库 / 投票 */
@RestController
@RequestMapping("/api/composer")
@RequiredArgsConstructor
public class ComposerController {

    private final ComposerService composerService;

    /** 发帖配图上传，返回 /post-images/xxx.{jpg|png|gif|webp} */
    @PostMapping("/image")
    public ApiResponse<Map<String, String>> uploadImage(@RequestBody UploadImageRequest req) {
        return ApiResponse.ok(Map.of("path", composerService.uploadImage(req, "post")));
    }

    /** 发帖视频上传（multipart 直传，≤100MB），返回 /post-videos/xxx.{mp4|webm|mov} */
    @PostMapping(value = "/video", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Map<String, String>> uploadVideo(
            @org.springframework.web.bind.annotation.RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        return ApiResponse.ok(Map.of("path", composerService.uploadVideo(file)));
    }

    /** 上传表情到公共库 */
    @PostMapping("/stickers")
    public ApiResponse<Sticker> uploadSticker(
            @RequestBody UploadImageRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(composerService.uploadSticker(req, userId));
    }

    /** 公共表情库列表 */
    @GetMapping("/stickers")
    public ApiResponse<List<Sticker>> stickers(@RequestParam(defaultValue = "100") int limit) {
        return ApiResponse.ok(composerService.listStickers(limit));
    }

    /** 投票详情 */
    @GetMapping("/posts/{postId}/poll")
    public ApiResponse<Map<String, Object>> pollDetail(
            @PathVariable Long postId,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(composerService.pollDetail(postId, userId));
    }

    /** 投票 */
    @PostMapping("/posts/{postId}/vote")
    public ApiResponse<Map<String, Object>> vote(
            @PathVariable Long postId,
            @RequestBody VoteRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        composerService.vote(postId, req.getOptionId(), userId);
        return ApiResponse.ok(Map.of());
    }
}
