package com.undercurrent.controller;

import com.undercurrent.common.ApiResponse;
import com.undercurrent.common.BusinessException;
import com.undercurrent.mapper.CollectionMapper;
import com.undercurrent.mapper.NotificationMapper;
import com.undercurrent.mapper.TrackMapper;
import com.undercurrent.service.UserSettingsService;
import com.undercurrent.vo.CollectionVO;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 专辑 / EP 与社区歌单接口（统一表 collection + collection_track + collection_like） */
@RestController
@RequestMapping("/api/collections")
@RequiredArgsConstructor
public class CollectionController {

    private final CollectionMapper collectionMapper;
    private final TrackMapper trackMapper;
    private final NotificationMapper notificationMapper;
    private final UserSettingsService settingsService;

    public record CreateCollectionRequest(String kind, String title, String description, String cover, String visibility) {}

    @GetMapping
    public ApiResponse<List<CollectionVO>> list(
            @RequestParam(required = false) String kind,
            @RequestParam(required = false) Long ownerId,
            @RequestParam(defaultValue = "false") boolean mine,
            @RequestParam(defaultValue = "false") boolean saved,
            @RequestParam(required = false) Long savedByUserId,
            @RequestParam(required = false) Long trackId,
            @RequestParam(defaultValue = "30") int limit,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        Long effectiveSavedBy = savedByUserId != null ? savedByUserId : (saved ? userId : null);
        if (mine && userId == null) {
            return ApiResponse.ok(List.of());
        }
        if (saved && effectiveSavedBy == null) {
            return ApiResponse.ok(List.of());
        }
        String k = (kind == null || kind.isBlank() || "all".equals(kind)) ? null : kind.trim().toLowerCase();
        if (k != null && !"album".equals(k) && !"playlist".equals(k)) {
            throw new BusinessException(400, "不支持的合集类型");
        }
        return ApiResponse.ok(collectionMapper.selectList(
                k, ownerId, mine, saved || savedByUserId != null, effectiveSavedBy,
                trackId, userId, Math.min(100, Math.max(1, limit))));
    }

    @GetMapping("/{id}")
    public ApiResponse<CollectionVO> detail(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        CollectionVO vo = collectionMapper.selectDetail(id, userId);
        if (vo == null) {
            throw BusinessException.notFound("合集");
        }
        vo.setTracks(collectionMapper.selectTracks(id, userId));
        vo.setLikers(collectionMapper.selectLikers(id, 12));
        vo.setMoreByOwner(collectionMapper.selectMoreByOwner(vo.getOwner().getId(), id, userId, 6));
        return ApiResponse.ok(vo);
    }

    @PostMapping
    @Transactional
    public ApiResponse<CollectionVO> create(
            @RequestBody CreateCollectionRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        String title = req.title() == null ? "" : req.title().trim();
        if (title.isEmpty() || title.length() > 80) {
            throw new BusinessException(400, "标题需为 1–80 字");
        }
        String kind = "album".equalsIgnoreCase(req.kind()) ? "album" : "playlist";
        String vis = "private".equalsIgnoreCase(req.visibility()) ? "private" : "public";
        String desc = req.description() == null || req.description().isBlank() ? null : req.description().trim();
        if (desc != null && desc.length() > 300) desc = desc.substring(0, 300);
        String cover = req.cover() == null || req.cover().isBlank() ? null : req.cover().trim();

        collectionMapper.insert(userId, kind, title, desc, cover, vis);
        Long id = collectionMapper.selectLatestId(userId);
        CollectionVO vo = collectionMapper.selectDetail(id, userId);
        vo.setTracks(List.of());
        vo.setLikers(List.of());
        vo.setMoreByOwner(List.of());
        return ApiResponse.ok(vo);
    }

    @PutMapping("/{id}")
    @Transactional
    public ApiResponse<CollectionVO> update(
            @PathVariable Long id,
            @RequestBody CreateCollectionRequest req,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        assertOwner(id, userId);
        CollectionVO existing = collectionMapper.selectDetail(id, userId);
        String title = req.title() == null ? existing.getTitle() : req.title().trim();
        if (title.isEmpty() || title.length() > 80) {
            throw new BusinessException(400, "标题需为 1–80 字");
        }
        String kind = req.kind() == null || req.kind().isBlank()
                ? existing.getKind()
                : ("album".equalsIgnoreCase(req.kind()) ? "album" : "playlist");
        String vis = req.visibility() == null || req.visibility().isBlank()
                ? existing.getVisibility()
                : ("private".equalsIgnoreCase(req.visibility()) ? "private" : "public");
        String desc = req.description() == null
                ? existing.getDescription()
                : (req.description().isBlank() ? null : req.description().trim());
        if (desc != null && desc.length() > 300) desc = desc.substring(0, 300);
        String cover = req.cover() == null
                ? existing.getCover()
                : (req.cover().isBlank() ? null : req.cover().trim());

        collectionMapper.updateByOwner(id, userId, kind, title, desc, cover, vis);
        CollectionVO vo = collectionMapper.selectDetail(id, userId);
        vo.setTracks(collectionMapper.selectTracks(id, userId));
        vo.setLikers(collectionMapper.selectLikers(id, 12));
        vo.setMoreByOwner(collectionMapper.selectMoreByOwner(vo.getOwner().getId(), id, userId, 6));
        return ApiResponse.ok(vo);
    }

    @PostMapping("/{id}/like")
    @Transactional
    public ApiResponse<Map<String, Object>> toggleLike(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        if (userId == null) throw new BusinessException(401, "请先登录");
        CollectionVO col = collectionMapper.selectDetail(id, userId);
        if (col == null) throw BusinessException.notFound("合集");
        boolean already = collectionMapper.existsLike(id, userId) > 0;
        if (already) {
            collectionMapper.deleteLike(id, userId);
        } else {
            collectionMapper.insertLike(id, userId);
            if (!userId.equals(col.getOwner().getId()) && settingsService.canNotify(col.getOwner().getId(), "collection")) {
                notificationMapper.insert(
                        col.getOwner().getId(),
                        userId,
                        "collection",
                        "收藏了你的" + ("album".equals(col.getKind()) ? "专辑" : "歌单") + "「" + col.getTitle() + "」",
                        "/collection/" + id
                );
            }
        }
        return ApiResponse.ok(Map.of(
                "liked", !already,
                "likes", collectionMapper.countLikes(id)
        ));
    }

    @DeleteMapping("/{id}")
    @Transactional
    public ApiResponse<Void> delete(
            @PathVariable Long id,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        assertOwner(id, userId);
        collectionMapper.deleteTracksByCollection(id);
        collectionMapper.deleteLikesByCollection(id);
        collectionMapper.deleteByOwner(id, userId);
        return ApiResponse.ok(null);
    }

    @PostMapping("/{id}/tracks")
    @Transactional
    public ApiResponse<Map<String, Object>> addTrack(
            @PathVariable Long id,
            @RequestBody Map<String, Long> body,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        assertOwner(id, userId);
        Long trackId = body == null ? null : body.get("trackId");
        if (trackId == null || trackMapper.selectLikesCount(trackId) == null) {
            throw BusinessException.notFound("作品");
        }
        int inserted = collectionMapper.insertTrack(id, trackId, collectionMapper.nextSortOrder(id));
        if (inserted > 0) {
            collectionMapper.touchUpdatedAt(id);
        }
        return ApiResponse.ok(Map.of(
                "ok", true,
                "added", inserted > 0,
                "trackCount", collectionMapper.countTracks(id)
        ));
    }

    @DeleteMapping("/{id}/tracks/{trackId}")
    @Transactional
    public ApiResponse<Map<String, Object>> removeTrack(
            @PathVariable Long id,
            @PathVariable Long trackId,
            @RequestHeader(value = "X-User-Id", required = false) Long userId) {
        assertOwner(id, userId);
        collectionMapper.deleteTrack(id, trackId);
        collectionMapper.touchUpdatedAt(id);
        return ApiResponse.ok(Map.of(
                "ok", true,
                "trackCount", collectionMapper.countTracks(id)
        ));
    }

    private void assertOwner(Long id, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Long ownerId = collectionMapper.selectOwnerId(id);
        if (ownerId == null) {
            throw BusinessException.notFound("合集");
        }
        if (!userId.equals(ownerId)) {
            throw new BusinessException(403, "只能修改自己创建的合集");
        }
    }
}
