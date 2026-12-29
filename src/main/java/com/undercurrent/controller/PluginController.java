package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.common.BusinessException;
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
            @RequestParam(defaultValue = "20") int size,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(pluginService.list(category, keyword, userId,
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

    @PostMapping("/{id}/download")
    public ApiResponse<Map<String, Object>> download(@PathVariable Long id) {
        return ApiResponse.ok(Map.of("downloads", pluginService.recordDownload(id)));
    }

    @PutMapping("/{id}")
    public ApiResponse<PluginVO> update(@PathVariable Long id,
                                        @RequestBody CreatePluginRequest req,
                                        @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        return ApiResponse.ok(pluginService.update(id, req, userId));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id,
                                    @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        pluginService.delete(id, userId);
        return ApiResponse.ok(null);
    }

    /** 封面图上传：base64 dataUrl，返回 /plugin-covers/xxx */
    @PostMapping("/upload-cover")
    public ApiResponse<Map<String, String>> uploadCover(
            @RequestBody Map<String, String> req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) throw new BusinessException(401, "请先登录");
        return ApiResponse.ok(Map.of("path", pluginUploadService.uploadCover(req)));
    }

    /** 插件包 / 安装包上传：multipart，≤100MB，返回 path + fileName */
    @PostMapping(value = "/upload-file", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<Map<String, String>> uploadFile(
            @org.springframework.web.bind.annotation.RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) throw new BusinessException(401, "请先登录");
        return ApiResponse.ok(pluginUploadService.uploadPackage(file));
    }
}
