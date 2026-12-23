package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.common.BusinessException;
import com.undercurrent.mapper.ReportMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Set;

@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class ReportController {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "post", "track", "plugin", "user", "reply", "track_comment"
    );

    private final ReportMapper reportMapper;

    public record CreateReportRequest(String targetType, Long targetId, String reason, String detail) {}

    @PostMapping
    public ApiResponse<Map<String, Object>> create(
            @RequestBody CreateReportRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        String type = req.targetType() == null ? "" : req.targetType().trim().toLowerCase();
        if (!ALLOWED_TYPES.contains(type)) {
            throw new BusinessException(400, "不支持的举报类型");
        }
        if (req.targetId() == null || req.targetId() <= 0) {
            throw new BusinessException(400, "举报目标无效");
        }
        String reason = req.reason() == null ? "" : req.reason().trim();
        if (reason.isEmpty() || reason.length() > 64) {
            throw new BusinessException(400, "请选择举报原因");
        }
        String detail = req.detail() == null ? null : req.detail().trim();
        if (detail != null && detail.isEmpty()) detail = null;
        if (detail != null && detail.length() > 500) detail = detail.substring(0, 500);

        reportMapper.insert(userId, type, req.targetId(), reason, detail);
        return ApiResponse.ok(Map.of("ok", true));
    }
}
