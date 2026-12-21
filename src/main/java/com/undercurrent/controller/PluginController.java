package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.common.PageResult;
import com.undercurrent.dto.CreatePluginRequest;
import com.undercurrent.service.PluginService;
import com.undercurrent.service.PluginUploadService;
import com.undercurrent.vo.PluginVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/plugins")
@RequiredArgsConstructor
public class PluginController {

    private final PluginService pluginService;
    private final PluginUploadService pluginUploadService;

    /** GET /api/plugins?category=效果器&keyword=&page=1&size=20 */
    @GetMapping
    public ApiResponse<PageResult<PluginVO>> list(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(pluginService.list(category, keyword,
                Math.max(1, page), Math.min(100, Math.max(1, size))));
    }

    @GetMapping("/{id}")
    public ApiResponse<PluginVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(pluginService.detail(id));
    }

    /** POST /api/plugins 上传插件（当前登录用户为作者） */
    @PostMapping
    public ApiResponse<PluginVO> create(@Valid @RequestBody CreatePluginRequest req,
                                        @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(pluginService.create(req, userId));
    }

    /** 封面图上传：base64 dataUrl，返回 /plugin-covers/xxx */
    @PostMapping("/upload-cover")
    public ApiResponse<Map<String, String>> uploadCover(@RequestBody Map<String, String> req) {
        return ApiResponse.ok(Map.of("path", pluginUploadService.uploadCover(req)));
    }

    /** 插件包 / 安装包上传：multipart，≤100MB，返回 path + fileName */
    @PostMapping(value = "/upload-file", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Map<String, String>> uploadFile(
            @org.springframework.web.bind.annotation.RequestParam("file") org.springframework.web.multipart.MultipartFile file) {
        return ApiResponse.ok(pluginUploadService.uploadPackage(file));
    }
}
