package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.common.PageResult;
import com.undercurrent.domain.Track;
import com.undercurrent.dto.CreateTrackCommentRequest;
import com.undercurrent.dto.CreateTrackRequest;
import com.undercurrent.mapper.MetaMapper;
import com.undercurrent.mapper.NotificationMapper;
import com.undercurrent.mapper.TrackMapper;
import com.undercurrent.mapper.UserMapper;
import com.undercurrent.vo.TrackCommentVO;
import com.undercurrent.vo.TrackVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class TrackService {

    private final TrackMapper trackMapper;
    private final MetaMapper metaMapper;
    private final NotificationMapper notificationMapper;
    private final UserMapper userMapper;
    private final NotificationService notificationService;
    private final UserSettingsService settingsService;

    public PageResult<TrackVO> list(String genre, String keyword, Long artistId, String sort,
                                    Long viewerId, int page, int size) {
        return list(genre, keyword, artistId, false, null, null, sort, viewerId, page, size);
    }

    public PageResult<TrackVO> list(String genre, String keyword, Long artistId, boolean following,
                                    Integer bpmMin, Integer bpmMax, String sort,
                                    Long viewerId, int page, int size) {
        Integer genreId = null;
        if (genre != null && !genre.isBlank() && !"全部".equals(genre)) {
            genreId = metaMapper.findGenreIdByName(genre);
            if (genreId == null) {
                throw new BusinessException(400, "流派不存在: " + genre);
            }
        }
        int offset = Math.max(0, (page - 1) * size);
        List<TrackVO> rows = trackMapper.selectList(genreId, keyword, artistId, following, bpmMin, bpmMax, sort, viewerId, offset, size);
        long total = trackMapper.countList(genreId, keyword, artistId, following, bpmMin, bpmMax, viewerId);
        return PageResult.of(rows, total, page, size);
    }

    public List<TrackVO> likedByUser(Long userId, int limit) {
        if (userId == null) {
            return List.of();
        }
        return trackMapper.selectLikedByUser(userId, limit);
    }

    public TrackVO detail(Long id, Long viewerId) {
        TrackVO vo = trackMapper.selectDetail(id, viewerId);
        if (vo == null) {
            throw BusinessException.notFound("作品");
        }
        return vo;
    }

    /** 上传作品：支持真实音频路径与真实时长 */
    @Transactional
    public TrackVO create(CreateTrackRequest req, Long artistId) {
        if (artistId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Integer genreId = null;
        if (req.getGenre() != null && !req.getGenre().isBlank()
                && !"全部".equals(req.getGenre())) {
            genreId = metaMapper.findGenreIdByName(req.getGenre());
        }
        Track t = new Track();
        t.setArtistId(artistId);
        t.setTitle(req.getTitle().trim());
        t.setGenreId(genreId);
        t.setBpm(req.getBpm() == null ? 90 : req.getBpm());
        t.setMusicalKey(req.getMusicalKey());
        t.setDurationSec(req.getDurationSec() != null && req.getDurationSec() > 0 ? req.getDurationSec() : 180);
        t.setCover(trimToNull(req.getCover()));
        t.setAudioPath(trimToNull(req.getAudioPath()));
        t.setAudioName(trimToNull(req.getAudioName()));
        t.setBlurb(trimToNull(req.getBlurb()));
        t.setLyrics(trimToNull(req.getLyrics()));
        t.setReleasedAt(java.time.LocalDateTime.now());
        trackMapper.insert(t);

        if (req.getTags() != null && !req.getTags().isEmpty()) {
            trackMapper.insertTags(t.getId(), req.getTags());
        }
        return detail(t.getId(), artistId);
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /** 播放计数 +1，返回最新播放量 */
    @Transactional
    public Map<String, Object> play(Long id) {
        Integer likes = trackMapper.selectLikesCount(id);
        if (likes == null) {
            throw BusinessException.notFound("作品");
        }
        trackMapper.addPlays(id);
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("ok", true);
        return r;
    }

    @Transactional
    public Map<String, Object> toggleLike(Long trackId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (trackMapper.selectLikesCount(trackId) == null) {
            throw BusinessException.notFound("作品");
        }
        Long artistId = trackMapper.selectArtistId(trackId);
        if (artistId != null && userMapper.existsBlockEither(userId, artistId) > 0) {
            throw new BusinessException(403, "由于拉黑关系，无法互动");
        }
        boolean liked = trackMapper.existsLike(userId, trackId) > 0;
        if (liked) {
            if (trackMapper.deleteLike(userId, trackId) > 0) {
                trackMapper.addLikeCount(trackId, -1);
            }
        } else {
            if (trackMapper.insertLike(userId, trackId) > 0) {
                trackMapper.addLikeCount(trackId, 1);
                if (artistId != null && !artistId.equals(userId) && settingsService.canNotify(artistId, "like")) {
                    String title = trackMapper.selectTitle(trackId);
                    notificationMapper.insert(artistId, userId, "like",
                            "赞了你的作品「" + (title == null ? "" : title) + "」", "/track/" + trackId);
                }
            }
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("liked", !liked);
        r.put("likes", trackMapper.selectLikesCount(trackId));
        return r;
    }

    public List<TrackCommentVO> comments(Long trackId, Long viewerId) {
        if (trackMapper.selectLikesCount(trackId) == null) {
            throw BusinessException.notFound("作品");
        }
        return trackMapper.selectComments(trackId, viewerId);
    }

    @Transactional
    public TrackCommentVO addComment(Long trackId, Long userId, CreateTrackCommentRequest req) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (trackMapper.selectLikesCount(trackId) == null) {
            throw BusinessException.notFound("作品");
        }
        Long artistId = trackMapper.selectArtistId(trackId);
        if (artistId != null && userMapper.existsBlockEither(userId, artistId) > 0) {
            throw new BusinessException(403, "由于拉黑关系，无法评论");
        }
        if (req.getParentId() != null) {
            Long pTrack = trackMapper.selectCommentTrackId(req.getParentId());
            if (pTrack == null || !trackId.equals(pTrack)) {
                throw new BusinessException(400, "引用的父评论不存在");
            }
        }
        trackMapper.insertComment(trackId, userId, req.getParentId(), req.getAtSec(), req.getBody().trim());
        trackMapper.addCommentsCount(trackId, 1);
        boolean notifiedArtist = false;
        if (artistId != null && !artistId.equals(userId) && settingsService.canNotify(artistId, "reply")) {
            String preview = req.getBody().trim();
            if (preview.length() > 36) preview = preview.substring(0, 36) + "…";
            notificationMapper.insert(artistId, userId, "reply", preview, "/track/" + trackId);
            notifiedArtist = true;
        }
        notificationService.notifyMentions(req.getBody().trim(), userId, notifiedArtist ? artistId : null,
                "在评论中提到了你", "/track/" + trackId);
        Long cid = trackMapper.selectLatestCommentId(trackId, userId);
        return trackMapper.selectCommentById(cid, userId);
    }

    @Transactional
    public Map<String, Object> toggleCommentReaction(Long trackId, Long commentId, String kind, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (!"like".equals(kind) && !"dislike".equals(kind)) {
            throw new BusinessException(400, "不支持的互动类型");
        }
        Long ownerTrack = trackMapper.selectCommentTrackId(commentId);
        if (ownerTrack == null || !trackId.equals(ownerTrack)) {
            throw BusinessException.notFound("评论");
        }
        String current = trackMapper.selectCommentReaction(userId, commentId);
        String next;
        if (kind.equals(current)) {
            trackMapper.deleteCommentReaction(userId, commentId);
            next = null;
        } else {
            try {
                trackMapper.deleteCommentReaction(userId, commentId);
                trackMapper.upsertCommentReaction(userId, commentId, kind);
            } catch (org.springframework.dao.DuplicateKeyException ignored) {
                trackMapper.deleteCommentReaction(userId, commentId);
                trackMapper.upsertCommentReaction(userId, commentId, kind);
            }
            next = kind;
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("myReaction", next);
        out.put("likesCount", trackMapper.countCommentReactions(commentId, "like"));
        out.put("dislikesCount", trackMapper.countCommentReactions(commentId, "dislike"));
        return out;
    }

    /** 编辑作品（仅作者） */
    @Transactional
    public TrackVO update(Long id, CreateTrackRequest req, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Long artistId = trackMapper.selectArtistId(id);
        if (artistId == null) {
            throw BusinessException.notFound("作品");
        }
        if (!userId.equals(artistId)) {
            throw new BusinessException(403, "只能编辑自己上传的作品");
        }
        if (req.getTitle() == null || req.getTitle().trim().isEmpty()) {
            throw new BusinessException(400, "作品名不能为空");
        }
        TrackVO cur = trackMapper.selectDetail(id, userId);
        Integer genreId = null;
        String genreName = req.getGenre() != null ? req.getGenre() : (cur != null ? cur.getGenre() : null);
        if (genreName != null && !genreName.isBlank() && !"全部".equals(genreName)) {
            genreId = metaMapper.findGenreIdByName(genreName);
        }
        Track t = new Track();
        t.setId(id);
        t.setArtistId(userId);
        t.setTitle(req.getTitle().trim());
        t.setGenreId(genreId);
        t.setBpm(req.getBpm() != null ? req.getBpm() : (cur != null && cur.getBpm() != null ? cur.getBpm() : 90));
        t.setMusicalKey(req.getMusicalKey() != null ? trimToNull(req.getMusicalKey()) : (cur != null ? cur.getMusicalKey() : null));
        t.setBlurb(req.getBlurb() != null ? trimToNull(req.getBlurb()) : (cur != null ? cur.getBlurb() : null));
        t.setLyrics(req.getLyrics() != null ? trimToNull(req.getLyrics()) : (cur != null ? cur.getLyrics() : null));
        t.setCover(req.getCover() != null ? trimToNull(req.getCover()) : (cur != null ? cur.getCover() : null));
        trackMapper.updateTrack(t);
        if (req.getTags() != null) {
            trackMapper.deleteTags(id);
            List<String> cleanTags = req.getTags().stream()
                    .filter(s -> s != null && !s.isBlank()).map(String::trim).distinct().toList();
            if (!cleanTags.isEmpty()) {
                trackMapper.insertTags(id, cleanTags);
            }
        }
        return detail(id, userId);
    }

    /** 删除作品（仅作者） */
    @Transactional
    public void delete(Long id, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Long artistId = trackMapper.selectArtistId(id);
        if (artistId == null) {
            throw BusinessException.notFound("作品");
        }
        if (!userId.equals(artistId)) {
            throw new BusinessException(403, "只能删除自己上传的作品");
        }
        trackMapper.deleteCommentReactionsByTrack(id);
        trackMapper.deleteCommentsByTrack(id);
        trackMapper.deleteLikesByTrack(id);
        trackMapper.deleteTags(id);
        trackMapper.clearDmTrackRef(id);
        trackMapper.clearPostAttachmentTrackRef(id);
        trackMapper.clearPostMusicTrackRef(id);
        trackMapper.deleteFromCollections(id);
        trackMapper.deleteTrack(id, userId);
    }

    @Transactional
    public void deleteComment(Long trackId, Long commentId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        int deleted = trackMapper.deleteComment(commentId, trackId, userId);
        if (deleted > 0) {
            trackMapper.addCommentsCount(trackId, -1);
        }
    }
}
