package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.common.PageResult;
import com.undercurrent.dto.CreateTrackCommentRequest;
import com.undercurrent.dto.CreateTrackRequest;
import com.undercurrent.service.TrackService;
import com.undercurrent.service.TrackUploadService;
import com.undercurrent.vo.TrackCommentVO;
import com.undercurrent.vo.TrackVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/tracks")
@RequiredArgsConstructor
public class TrackController {

    private final TrackService trackService;
    private final TrackUploadService trackUploadService;

    /**
     * 作品列表
     * GET /api/tracks?genre=Boom Bap&sort=latest|plays|likes&page=1&size=20
     */
    @GetMapping
    public ApiResponse<PageResult<TrackVO>> list(
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "latest") String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(trackService.list(genre, keyword, sort, userId,
                Math.max(1, page), Math.min(100, Math.max(1, size))));
    }

    @GetMapping("/{id}")
    public ApiResponse<TrackVO> detail(@PathVariable Long id,
                                       @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(trackService.detail(id, userId));
    }

    /** 上传作品 */
    @PostMapping
    public ApiResponse<TrackVO> create(@Valid @RequestBody CreateTrackRequest req,
                                       @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(trackService.create(req, userId));
    }

    /** 封面图上传：base64 dataUrl，返回 /track-covers/xxx */
    @PostMapping("/upload-cover")
    public ApiResponse<Map<String, String>> uploadCover(@RequestBody Map<String, String> req) {
        return ApiResponse.ok(Map.of("path", trackUploadService.uploadCover(req)));
    }

    /** 音频流式上传：multipart ≤50MB，返回 path + fileName + fileSize */
    @PostMapping(value = "/upload-audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Map<String, Object>> uploadAudio(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(trackUploadService.uploadAudio(file));
    }

    /** 播放计数 +1 */
    @PostMapping("/{id}/play")
    public ApiResponse<Map<String, Object>> play(@PathVariable Long id) {
        return ApiResponse.ok(trackService.play(id));
    }

    @PostMapping("/{id}/like")
    public ApiResponse<Map<String, Object>> like(@PathVariable Long id,
                                                 @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(trackService.toggleLike(id, userId));
    }

    @GetMapping("/{id}/comments")
    public ApiResponse<List<TrackCommentVO>> comments(@PathVariable Long id) {
        return ApiResponse.ok(trackService.comments(id));
    }

    @PostMapping("/{id}/comments")
    public ApiResponse<TrackCommentVO> addComment(@PathVariable Long id,
                                                    @Valid @RequestBody CreateTrackCommentRequest req,
                                                    @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(trackService.addComment(id, userId, req));
    }

    @DeleteMapping("/{id}/comments/{commentId}")
    public ApiResponse<Void> deleteComment(@PathVariable Long id,
                                           @PathVariable Long commentId,
                                           @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        trackService.deleteComment(id, commentId, userId);
        return ApiResponse.ok(null);
    }
}
