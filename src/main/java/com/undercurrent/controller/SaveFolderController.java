package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.common.BusinessException;
import com.undercurrent.mapper.PostMapper;
import com.undercurrent.mapper.SaveFolderMapper;
import com.undercurrent.vo.PostVO;
import com.undercurrent.vo.SaveFolderVO;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 收藏夹自定义分类（默认“收藏夹”对应 post_save.folder_id IS NULL） */
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class SaveFolderController {

    private final SaveFolderMapper saveFolderMapper;
    private final PostMapper postMapper;

    public record FolderRequest(String name) {}

    @GetMapping("/saves/folders")
    public ApiResponse<Map<String, Object>> listFolders(
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) {
            return ApiResponse.ok(Map.of("defaultCount", 0, "folders", List.of()));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("defaultCount", saveFolderMapper.countDefault(userId));
        out.put("folders", saveFolderMapper.selectFolders(userId));
        return ApiResponse.ok(out);
    }

    @PostMapping("/saves/folders")
    @Transactional
    public ApiResponse<SaveFolderVO> createFolder(
            @RequestBody FolderRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) throw new BusinessException(401, "请先登录");
        String name = normalizeName(req == null ? null : req.name());
        if (saveFolderMapper.countByUser(userId) >= 20) {
            throw new BusinessException(400, "最多创建 20 个分类");
        }
        if (saveFolderMapper.existsName(userId, name, null) > 0) {
            throw new BusinessException(400, "分类名称已存在");
        }
        int nextOrder = saveFolderMapper.countByUser(userId) + 1;
        saveFolderMapper.insert(userId, name, nextOrder);
        Long id = saveFolderMapper.selectLatestId(userId);
        return ApiResponse.ok(saveFolderMapper.selectById(id, userId));
    }

    @PutMapping("/saves/folders/{id}")
    @Transactional
    public ApiResponse<SaveFolderVO> renameFolder(
            @PathVariable Long id,
            @RequestBody FolderRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        assertOwner(id, userId);
        String name = normalizeName(req == null ? null : req.name());
        if (saveFolderMapper.existsName(userId, name, id) > 0) {
            throw new BusinessException(400, "分类名称已存在");
        }
        saveFolderMapper.rename(id, userId, name);
        return ApiResponse.ok(saveFolderMapper.selectById(id, userId));
    }

    @DeleteMapping("/saves/folders/{id}")
    @Transactional
    public ApiResponse<Void> deleteFolder(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        assertOwner(id, userId);
        // 安全回退：删分类不丢收藏，自动归回默认「收藏夹」
        saveFolderMapper.clearFolderRefs(id, userId);
        saveFolderMapper.deleteByOwner(id, userId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/saves/posts")
    public ApiResponse<List<PostVO>> listSavedPosts(
            @RequestParam(required = false, defaultValue = "0") Long folderId,
            @RequestParam(defaultValue = "100") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) {
            return ApiResponse.ok(List.of());
        }
        if (folderId != null && folderId > 0) {
            Long ownerId = saveFolderMapper.selectOwnerId(folderId);
            if (ownerId == null || !userId.equals(ownerId)) {
                throw BusinessException.notFound("分类");
            }
        }
        return ApiResponse.ok(saveFolderMapper.selectPostsByFolder(userId, folderId, Math.min(100, Math.max(1, limit))));
    }

    @PutMapping("/posts/{id}/save-folder")
    @Transactional
    public ApiResponse<Map<String, Object>> movePostFolder(
            @PathVariable Long id,
            @RequestBody Map<String, Object> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) throw new BusinessException(401, "请先登录");
        if (postMapper.selectLikesCount(id) == null) throw BusinessException.notFound("帖子");

        Long folderId = null;
        if (body != null && body.get("folderId") != null) {
            long parsed = Long.parseLong(String.valueOf(body.get("folderId")));
            if (parsed > 0) {
                Long ownerId = saveFolderMapper.selectOwnerId(parsed);
                if (ownerId == null || !userId.equals(ownerId)) {
                    throw BusinessException.notFound("分类");
                }
                folderId = parsed;
            }
        }
        saveFolderMapper.upsertSaveFolder(userId, id, folderId);
        saveFolderMapper.updateSaveFolder(userId, id, folderId);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("saved", true);
        res.put("folderId", folderId == null ? 0 : folderId);
        return ApiResponse.ok(res);
    }

    private String normalizeName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty() || name.length() > 20) {
            throw new BusinessException(400, "分类名称需为 1–20 字");
        }
        if ("收藏夹".equals(name)) {
            throw new BusinessException(400, "「收藏夹」为默认分类名称，请换一个");
        }
        return name;
    }

    private void assertOwner(Long id, Long userId) {
        if (userId == null) throw new BusinessException(401, "请先登录");
        Long ownerId = saveFolderMapper.selectOwnerId(id);
        if (ownerId == null) throw BusinessException.notFound("分类");
        if (!userId.equals(ownerId)) throw new BusinessException(403, "只能管理自己的收藏分类");
    }
}
