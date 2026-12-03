package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.common.PageResult;
import com.undercurrent.domain.Post;
import com.undercurrent.dto.CreatePostRequest;
import com.undercurrent.mapper.MetaMapper;
import com.undercurrent.mapper.PostMapper;
import com.undercurrent.vo.PostVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostMapper postMapper;
    private final MetaMapper metaMapper;
    private final ComposerService composerService;

    /** 频道名或 slug 解析成 id；「全部」或空返回 null 表示不过滤 */
    private Integer resolveChannel(String channel) {
        if (channel == null || channel.isBlank() || "全部".equals(channel) || "all".equalsIgnoreCase(channel)) {
            return null;
        }
        Integer id = metaMapper.findChannelIdByName(channel);
        if (id == null) {
            id = metaMapper.findChannelIdBySlug(channel);
        }
        if (id == null) {
            throw new BusinessException(400, "频道不存在: " + channel);
        }
        return id;
    }

    public PageResult<PostVO> list(String channel, String keyword, String tag,
                                     Long viewerId, int page, int size) {
        return list(channel, keyword, tag, null, viewerId, false, page, size);
    }

    /** 关注流：onlyFollowing=true 时只返回自己与已关注作者的帖子 */
    public PageResult<PostVO> list(String channel, String keyword, String tag,
                                     Long viewerId, boolean onlyFollowing, int page, int size) {
        return list(channel, keyword, tag, null, viewerId, onlyFollowing, page, size);
    }

    /** 带作者过滤：authorId 非空时只返回该用户的帖子（个人主页 / 悬停卡预览用） */
    public PageResult<PostVO> list(String channel, String keyword, String tag, Long authorId,
                                     Long viewerId, boolean onlyFollowing, int page, int size) {
        Integer channelId = resolveChannel(channel);
        int offset = Math.max(0, (page - 1) * size);
        List<PostVO> rows = postMapper.selectList(channelId, keyword, tag, authorId,
                viewerId, onlyFollowing, offset, size);
        long total = postMapper.countList(channelId, keyword, tag, authorId, viewerId, onlyFollowing);
        return PageResult.of(rows, total, page, size);
    }

    /** 引用选择器候选：saved 我收藏的 / liked 我点赞的 / mine 我发的 */
    public List<PostVO> candidates(String tab, Long viewerId, int limit) {
        if (viewerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        String t = tab == null ? "saved" : tab;
        if (!"saved".equals(t) && !"liked".equals(t) && !"mine".equals(t)) {
            throw new BusinessException(400, "不支持的类型: " + tab);
        }
        return postMapper.selectCandidates(viewerId, t, Math.min(100, Math.max(1, limit)));
    }

    public PostVO detail(Long id, Long viewerId) {        PostVO vo = postMapper.selectDetail(id, viewerId);
        if (vo == null) {
            throw BusinessException.notFound("帖子");
        }
        vo.setReplies(postMapper.selectReplies(id, viewerId));
        return vo;
    }

    @Transactional
    public PostVO create(CreatePostRequest req, Long authorId) {
        if (authorId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Integer channelId = resolveChannel(req.getChannel());
        if (channelId == null) {
            throw new BusinessException(400, "发帖必须指定频道");
        }

        Post t = new Post();
        t.setAuthorId(authorId);
        t.setChannelId(channelId);
        t.setBody(req.getBody());
        t.setPinned(false);
        t.setAttachmentKind(req.getAttachmentKind());
        t.setAttachmentTrackId(req.getAttachmentTrackId());
        // 多媒体：前端把图+视频按顺序混合在 images 里传，按 /post-videos/ 前缀拆开落库；
        // 为空时退化兼容旧的单 image 字段；image 列同步存首图
        List<String> media = (req.getImages() != null && !req.getImages().isEmpty())
                ? req.getImages()
                : (req.getImage() != null && !req.getImage().isBlank() ? List.of(req.getImage()) : List.of());
        List<String> imgs = new ArrayList<>();
        List<String> vids = new ArrayList<>();
        for (String m : media) {
            if (m != null && m.startsWith("/post-videos/")) vids.add(m);
            else if (m != null && !m.isBlank()) imgs.add(m);
        }
        if (!imgs.isEmpty()) {
            t.setImage(imgs.get(0));
            t.setImages(String.join(",", imgs));
        }
        if (!vids.isEmpty()) {
            t.setVideos(String.join(",", vids));
        }
        t.setQuotedPostId(req.getQuotedPostId());
        t.setMusicTrackId(req.getMusicTrackId());
        t.setPlace(req.getPlace() == null || req.getPlace().isBlank() ? null : req.getPlace().trim());
        // 发布设置：可见范围只接受三个枚举值，其余落 public；开关按截图默认值兜底
        String vis = req.getVisibility();
        t.setVisibility("private".equals(vis) || "blocked".equals(vis) ? vis : "public");
        t.setCollaborators(req.getCollaborators() == null || req.getCollaborators().isEmpty()
                ? null : String.join(",", req.getCollaborators().stream().map(String::valueOf).toList()));
        t.setHiddenFrom(req.getHiddenFrom() == null || req.getHiddenFrom().isEmpty()
                ? null : String.join(",", req.getHiddenFrom().stream().map(String::valueOf).toList()));
        t.setAiLabel(Boolean.TRUE.equals(req.getAiLabel()));
        t.setHideCounts(Boolean.TRUE.equals(req.getHideCounts()));
        t.setCommentsDisabled(Boolean.TRUE.equals(req.getCommentsDisabled()));
        t.setShareThreads(req.getShareThreads() == null || req.getShareThreads());
        t.setAutoThreads(Boolean.TRUE.equals(req.getAutoThreads()));
        t.setScheduledAt(parseSchedule(req.getScheduledAt()));
        t.setAltText(req.getAltText() == null || req.getAltText().isBlank() ? null : req.getAltText().trim());
        postMapper.insert(t);

        if (req.getTags() != null && !req.getTags().isEmpty()) {
            postMapper.insertTags(t.getId(), req.getTags());
        }
        if (req.getPoll() != null) {
            composerService.createPoll(t.getId(), req.getPoll());
        }
        return detail(t.getId(), authorId);
    }

    /** 解析定时发布时间：兼容 2026-12-03T10:00、带秒、带时区（ISO）三种；解析失败按立即发布 */
    private LocalDateTime parseSchedule(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String v = raw.trim();
        try {
            if (v.endsWith("Z") || v.matches(".*[+-]\\d{2}:?\\d{2}$")) {
                return OffsetDateTime.parse(v).toLocalDateTime();
            }
            if (v.length() <= 16) {
                return LocalDateTime.parse(v, DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm"));
            }
            return LocalDateTime.parse(v);
        } catch (Exception e) {
            return null;
        }
    }

    /** 点赞切换，返回最新状态与计数 */
    @Transactional
    public Map<String, Object> toggleLike(Long postId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (postMapper.selectLikesCount(postId) == null) {
            throw BusinessException.notFound("帖子");
        }
        boolean liked = postMapper.existsLike(userId, postId) > 0;
        if (liked) {
            postMapper.deleteLike(userId, postId);
            postMapper.addLikeCount(postId, -1);
        } else {
            postMapper.insertLike(userId, postId);
            postMapper.addLikeCount(postId, 1);
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("liked", !liked);
        r.put("likes", postMapper.selectLikesCount(postId));
        return r;
    }

    /** 收藏切换 */
    @Transactional
    public Map<String, Object> toggleSave(Long postId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        boolean saved = postMapper.existsSave(userId, postId) > 0;
        if (saved) {
            postMapper.deleteSave(userId, postId);
        } else {
            postMapper.insertSave(userId, postId);
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("saved", !saved);
        return r;
    }
}
