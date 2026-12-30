package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.common.PageResult;
import com.undercurrent.domain.Post;
import com.undercurrent.domain.PostReply;
import com.undercurrent.dto.CreatePostRequest;
import com.undercurrent.dto.CreateReplyRequest;
import com.undercurrent.mapper.MetaMapper;
import com.undercurrent.mapper.NotificationMapper;
import com.undercurrent.mapper.PostMapper;
import com.undercurrent.mapper.UserMapper;
import com.undercurrent.vo.PostVO;
import com.undercurrent.vo.ReplyVO;
import com.undercurrent.vo.UserProfileVO;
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
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class PostService {

    private final PostMapper postMapper;
    private final MetaMapper metaMapper;
    private final UserMapper userMapper;
    private final NotificationMapper notificationMapper;
    private final ComposerService composerService;
    private final NotificationService notificationService;
    private final UserSettingsService settingsService;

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

    /** 带作者与模块过滤：entryType = home / discussion，空表示不过滤（个人主页/搜索用） */
    public PageResult<PostVO> list(String channel, String keyword, String tag, Long authorId,
                                     Long viewerId, boolean onlyFollowing, int page, int size) {
        return list(channel, null, keyword, tag, authorId, viewerId, onlyFollowing, page, size);
    }

    public PageResult<PostVO> list(String channel, String entryType, String keyword, String tag, Long authorId,
                                     Long viewerId, boolean onlyFollowing, int page, int size) {
        Integer channelId = resolveChannel(channel);
        String normEntry = normalizeEntryFilter(entryType);
        int offset = Math.max(0, (page - 1) * size);
        List<PostVO> rows = postMapper.selectList(channelId, normEntry, keyword, tag, authorId,
                viewerId, onlyFollowing, offset, size);
        long total = postMapper.countList(channelId, normEntry, keyword, tag, authorId, viewerId, onlyFollowing);
        if (authorId == null && viewerId != null) {
            rows = settingsService.filterPostsForViewer(viewerId, rows);
        }
        return PageResult.of(rows, total, page, size);
    }

    private String normalizeEntryFilter(String entryType) {
        if ("home".equals(entryType) || "discussion".equals(entryType)) {
            return entryType;
        }
        return null;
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

    public PostVO detail(Long id, Long viewerId) {
        PostVO vo = postMapper.selectDetail(id, viewerId);
        if (vo == null) {
            throw BusinessException.notFound("帖子");
        }
        vo.setReplyBlockedReason(resolveInteractionBlockReason(
                vo.getAuthor() == null ? null : vo.getAuthor().getId(),
                vo.getCommentsDisabled(),
                vo.getReplyScope(),
                vo.getBody(),
                viewerId,
                "回复"
        ));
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
        t.setEntryType("discussion".equals(req.getEntryType()) ? "discussion" : "home");
        t.setBody(req.getBody() == null ? "" : req.getBody());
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
        Post quotedPost = null;
        if (req.getQuotedPostId() != null) {
            Post quoted = postMapper.selectReplyMeta(req.getQuotedPostId());
            if (quoted != null) {
                if (!canView(quoted, authorId)) {
                    throw BusinessException.notFound("引用的帖子");
                }
                if (!authorId.equals(quoted.getAuthorId()) && !settingsService.allowRepost(quoted.getAuthorId())) {
                    throw new BusinessException(403, "对方已关闭转发与引用");
                }
                checkInteractionScope(quoted, authorId, "引用");
                quotedPost = quoted;
            }
        }
        t.setQuotedPostId(req.getQuotedPostId());
        t.setMusicTrackId(req.getMusicTrackId());
        t.setPlace(req.getPlace() == null || req.getPlace().isBlank() ? null : req.getPlace().trim());
        // 发布设置：可见范围支持 public / followers / mutual / private / blocked；回复权限受可见范围约束
        String vis = req.getVisibility();
        String visibility = ("followers".equals(vis) || "mutual".equals(vis)
                || "private".equals(vis) || "blocked".equals(vis)) ? vis : "public";
        t.setVisibility(visibility);
        String scope = req.getReplyScope();
        String replyScope = "followers".equals(scope) || "mutual".equals(scope) ? scope : "anyone";
        if ("private".equals(visibility) || "blocked".equals(visibility)) {
            replyScope = "anyone";
        } else if ("followers".equals(visibility) && "anyone".equals(replyScope)) {
            replyScope = "followers";
        } else if ("mutual".equals(visibility) && !"mutual".equals(replyScope)) {
            replyScope = "mutual";
        }
        t.setReplyScope(replyScope);
        t.setCollaborators(req.getCollaborators() == null || req.getCollaborators().isEmpty()
                ? null : String.join(",", req.getCollaborators().stream().map(String::valueOf).toList()));
        t.setHiddenFrom(req.getHiddenFrom() == null || req.getHiddenFrom().isEmpty()
                ? null : String.join(",", req.getHiddenFrom().stream().map(String::valueOf).toList()));
        t.setAiLabel(Boolean.TRUE.equals(req.getAiLabel()));
        t.setHideCounts(Boolean.TRUE.equals(req.getHideCounts()));
        t.setCommentsDisabled(!("private".equals(visibility) || "blocked".equals(visibility))
                && Boolean.TRUE.equals(req.getCommentsDisabled()));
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
        if (quotedPost != null && !authorId.equals(quotedPost.getAuthorId())
                && settingsService.canNotify(quotedPost.getAuthorId(), "repost")) {
            notificationMapper.insert(quotedPost.getAuthorId(), authorId, "repost",
                    "引用转发了你的帖子", "/post/" + t.getId());
        }
        notificationService.notifyMentions(t.getBody(), authorId, null, "在帖子中提到了你", "/post/" + t.getId());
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
        Post target = postMapper.selectReplyMeta(postId);
        if (target == null || !canView(target, userId)) {
            throw BusinessException.notFound("帖子");
        }
        if (userMapper.existsBlockEither(userId, target.getAuthorId()) > 0) {
            throw new BusinessException(403, "由于拉黑关系，无法互动");
        }
        boolean liked = postMapper.existsLike(userId, postId) > 0;
        if (liked) {
            if (postMapper.deleteLike(userId, postId) > 0) {
                postMapper.addLikeCount(postId, -1);
            }
        } else {
            if (postMapper.insertLike(userId, postId) > 0) {
                postMapper.addLikeCount(postId, 1);
                if (!target.getAuthorId().equals(userId) && settingsService.canNotify(target.getAuthorId(), "like")) {
                    String preview = target.getBody() == null ? "赞了你的帖子"
                            : "赞了你的帖子「" + (target.getBody().length() > 24 ? target.getBody().substring(0, 24) + "…" : target.getBody()) + "」";
                    notificationMapper.insert(target.getAuthorId(), userId, "like", preview, "/post/" + postId);
                }
            }
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("liked", !liked);
        r.put("likes", postMapper.selectLikesCount(postId));
        return r;
    }

    /** 判断指定用户是否有权查看该帖子（与 PostMapper.xml visibilityWhere 保持一致） */
    public boolean canView(Post target, Long viewerId) {
        if (target == null) return false;
        if (viewerId != null && viewerId.equals(target.getAuthorId())) return true;
        if (target.getScheduledAt() != null && target.getScheduledAt().isAfter(LocalDateTime.now())) {
            return false;
        }
        String hidden = target.getHiddenFrom();
        if (viewerId != null && hidden != null && !hidden.isBlank()) {
            if (("," + hidden + ",").contains("," + viewerId + ",")) return false;
        }
        String vis = target.getVisibility();
        if (vis == null || "public".equals(vis)) return true;
        if (viewerId == null) return false;
        if ("followers".equals(vis)) {
            return userMapper.existsFollow(viewerId, target.getAuthorId()) > 0;
        }
        if ("mutual".equals(vis)) {
            return userMapper.existsFollow(viewerId, target.getAuthorId()) > 0
                    && userMapper.existsFollow(target.getAuthorId(), viewerId) > 0;
        }
        return false;
    }

    /** 校验「谁能回复和引用」与关闭评论状态，禁止则抛 403 */
    private void checkInteractionScope(Post target, Long actorId, String actionLabel) {
        String reason = resolveInteractionBlockReason(
                target.getAuthorId(),
                target.getCommentsDisabled(),
                target.getReplyScope(),
                target.getBody(),
                actorId,
                actionLabel
        );
        if (reason != null) {
            throw new BusinessException(403, reason);
        }
    }

    /** 返回当前用户无法回复/引用该帖子的原因；返回 null 表示允许 */
    private String resolveInteractionBlockReason(Long authorId, Boolean commentsDisabled,
                                                 String scope, String body,
                                                 Long actorId, String actionLabel) {
        if (Boolean.TRUE.equals(commentsDisabled)) {
            return "作者已关闭评论";
        }
        if (authorId != null && authorId.equals(actorId)) return null;
        if (scope == null || "anyone".equals(scope)) return null;
        if ("followers".equals(scope)) {
            if (actorId == null || userMapper.existsFollow(actorId, authorId) == 0) {
                return "仅作者的粉丝可" + actionLabel;
            }
            return null;
        }
        if ("mutual".equals(scope)) {
            if (actorId == null
                    || userMapper.existsFollow(actorId, authorId) == 0
                    || userMapper.existsFollow(authorId, actorId) == 0) {
                return "仅作者的互关好友可" + actionLabel;
            }
            return null;
        }
        // 兼容历史帖子已写入的 following / mentioned
        if ("following".equals(scope)) {
            if (actorId == null || userMapper.existsFollow(authorId, actorId) == 0) {
                return "仅作者关注的主页可" + actionLabel;
            }
            return null;
        }
        if ("mentioned".equals(scope)) {
            if (actorId == null) {
                return "仅作者提及的主页可" + actionLabel;
            }
            UserProfileVO actor = userMapper.selectProfile(actorId, null);
            String handle = actor == null ? null : actor.getHandle();
            String postBody = body == null ? "" : body;
            boolean mentioned = handle != null && !handle.isBlank() && Pattern.compile(
                    "(?i)(?:^|[^a-z0-9_.])@" + Pattern.quote(handle) + "(?:$|[^a-z0-9_.])"
            ).matcher(postBody).find();
            if (!mentioned) {
                return "仅作者提及的主页可" + actionLabel;
            }
        }
        return null;
    }

    /** 发表帖子回复：校验允许回复开关与回复权限范围，入库并更新计数 */
    @Transactional
    public ReplyVO reply(Long postId, CreateReplyRequest req, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Post target = postMapper.selectReplyMeta(postId);
        if (target == null || !canView(target, userId)) {
            throw BusinessException.notFound("帖子");
        }
        if (userMapper.existsBlockEither(userId, target.getAuthorId()) > 0) {
            throw new BusinessException(403, "由于拉黑关系，无法回复");
        }
        checkInteractionScope(target, userId, "回复");

        if (req.getParentId() != null) {
            PostReply parent = postMapper.selectReplyByIdRaw(req.getParentId());
            if (parent == null || !postId.equals(parent.getPostId())) {
                throw new BusinessException(400, "引用的父回复不存在");
            }
        }

        PostReply r = new PostReply();
        r.setPostId(postId);
        r.setAuthorId(userId);
        r.setParentId(req.getParentId());
        r.setBody(req.getBody().trim());
        postMapper.insertReply(r);
        postMapper.addReplyCount(postId, 1);

        boolean notifiedAuthor = false;
        if (!target.getAuthorId().equals(userId) && settingsService.canNotify(target.getAuthorId(), "reply")) {
            String preview = r.getBody().length() > 40 ? r.getBody().substring(0, 40) + "…" : r.getBody();
            notificationMapper.insert(target.getAuthorId(), userId, "reply", preview, "/post/" + postId);
            notifiedAuthor = true;
        }
        notificationService.notifyMentions(r.getBody(), userId, notifiedAuthor ? target.getAuthorId() : null,
                "在回复中提到了你", "/post/" + postId);
        return postMapper.selectReplyById(r.getId(), userId);
    }

    /** 点赞 / 取消点赞回复 */
    @Transactional
    public Map<String, Object> toggleReplyLike(Long postId, Long replyId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        PostReply target = postMapper.selectReplyByIdRaw(replyId);
        if (target == null || !postId.equals(target.getPostId())) {
            throw BusinessException.notFound("回复");
        }
        if (userMapper.existsBlockEither(userId, target.getAuthorId()) > 0) {
            throw new BusinessException(403, "由于拉黑关系，无法互动");
        }
        boolean liked = postMapper.existsReplyLike(userId, replyId) > 0;
        if (liked) {
            if (postMapper.deleteReplyLike(userId, replyId) > 0) {
                postMapper.addReplyLikeCount(replyId, -1);
            }
        } else {
            if (postMapper.insertReplyLike(userId, replyId) > 0) {
                postMapper.addReplyLikeCount(replyId, 1);
            }
            if (!target.getAuthorId().equals(userId) && settingsService.canNotify(target.getAuthorId(), "like")) {
                String preview = target.getBody() == null ? "赞了你的回复"
                        : "赞了你的回复「" + (target.getBody().length() > 24 ? target.getBody().substring(0, 24) + "…" : target.getBody()) + "」";
                notificationMapper.insert(target.getAuthorId(), userId, "like", preview, "/post/" + postId);
            }
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("liked", !liked);
        out.put("likes", postMapper.selectReplyLikesCount(replyId));
        return out;
    }

    /** 删除自己的回复 */
    @Transactional
    public void deleteReply(Long postId, Long replyId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        int deleted = postMapper.deleteReply(replyId, postId, userId);
        if (deleted > 0) {
            postMapper.addReplyCount(postId, -1);
        }
    }

    /** 编辑帖子（仅作者） */
    @Transactional
    public PostVO update(Long postId, CreatePostRequest req, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Post existing = postMapper.selectReplyMeta(postId);
        if (existing == null) {
            throw BusinessException.notFound("帖子");
        }
        if (!userId.equals(existing.getAuthorId())) {
            throw new BusinessException(403, "只能编辑自己发布的帖子");
        }
        if (req.getBody() == null || req.getBody().trim().isEmpty()) {
            throw new BusinessException(400, "正文不能为空");
        }
        Integer channelId = (req.getChannel() != null && !req.getChannel().isBlank())
                ? resolveChannel(req.getChannel())
                : null;
        PostVO cur = postMapper.selectDetail(postId, userId);
        if (channelId == null) {
            channelId = resolveChannel(cur != null ? cur.getChannel() : null);
        }
        String vis = req.getVisibility() != null ? req.getVisibility() : existing.getVisibility();
        String visibility = ("followers".equals(vis) || "mutual".equals(vis)
                || "private".equals(vis) || "blocked".equals(vis)) ? vis : "public";
        String scope = req.getReplyScope() != null ? req.getReplyScope() : existing.getReplyScope();
        String replyScope = "followers".equals(scope) || "mutual".equals(scope) ? scope : "anyone";
        if ("private".equals(visibility) || "blocked".equals(visibility)) {
            replyScope = "anyone";
        } else if ("followers".equals(visibility) && "anyone".equals(replyScope)) {
            replyScope = "followers";
        } else if ("mutual".equals(visibility) && !"mutual".equals(replyScope)) {
            replyScope = "mutual";
        }
        Post p = new Post();
        p.setId(postId);
        p.setAuthorId(userId);
        p.setChannelId(channelId);
        p.setBody(req.getBody().trim());
        p.setPlace(req.getPlace() != null
                ? (req.getPlace().isBlank() ? null : req.getPlace().trim())
                : (cur != null ? cur.getPlace() : null));
        p.setVisibility(visibility);
        p.setReplyScope(replyScope);
        p.setCommentsDisabled(!("private".equals(visibility) || "blocked".equals(visibility))
                && (req.getCommentsDisabled() != null ? req.getCommentsDisabled() : Boolean.TRUE.equals(existing.getCommentsDisabled())));
        p.setHideCounts(req.getHideCounts() != null
                ? req.getHideCounts()
                : (cur != null && Boolean.TRUE.equals(cur.getHideCounts())));
        postMapper.updatePost(p);
        if (req.getTags() != null) {
            postMapper.deleteTags(postId);
            List<String> cleanTags = req.getTags().stream()
                    .filter(s -> s != null && !s.isBlank()).map(String::trim).distinct().toList();
            if (!cleanTags.isEmpty()) {
                postMapper.insertTags(postId, cleanTags);
            }
        }
        return detail(postId, userId);
    }

    /** 删除帖子（仅作者）：级联清理关联表并解除私信/引用关联 */
    @Transactional
    public void delete(Long postId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Post existing = postMapper.selectReplyMeta(postId);
        if (existing == null) {
            throw BusinessException.notFound("帖子");
        }
        if (!userId.equals(existing.getAuthorId())) {
            throw new BusinessException(403, "只能删除自己发布的帖子");
        }
        postMapper.deleteReplyLikesByPost(postId);
        postMapper.deleteRepliesByPost(postId);
        postMapper.deleteLikesByPost(postId);
        postMapper.deleteSavesByPost(postId);
        postMapper.deleteTags(postId);
        postMapper.deletePollVotesByPost(postId);
        postMapper.deletePollOptionsByPost(postId);
        postMapper.deletePollByPost(postId);
        postMapper.clearDmPostRef(postId);
        postMapper.clearQuotedPostRef(postId);
        postMapper.deleteRestrictsByPost(postId);
        postMapper.deletePost(postId, userId);
    }

    /** 限制/取消限制该条内容（降低投放权重） */
    @Transactional
    public Map<String, Object> toggleRestrict(Long postId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Post target = postMapper.selectReplyMeta(postId);
        if (target == null) {
            throw BusinessException.notFound("帖子");
        }
        boolean restricted = postMapper.existsRestrict(userId, postId) > 0;
        if (restricted) {
            if (postMapper.deleteRestrict(userId, postId) > 0) {
                postMapper.addRestrictCount(postId, -1);
            }
        } else {
            if (postMapper.insertRestrict(userId, postId) > 0) {
                postMapper.addRestrictCount(postId, 1);
            }
        }
        Map<String, Object> r = new LinkedHashMap<>();
        r.put("restricted", !restricted);
        r.put("restrictCount", postMapper.selectRestrictCount(postId));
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
