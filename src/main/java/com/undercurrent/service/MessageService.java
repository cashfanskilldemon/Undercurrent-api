package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.domain.Post;
import com.undercurrent.dto.OpenConversationRequest;
import com.undercurrent.dto.SendMessageRequest;
import com.undercurrent.mapper.MessageMapper;
import com.undercurrent.mapper.NotificationMapper;
import com.undercurrent.mapper.PostMapper;
import com.undercurrent.mapper.TrackMapper;
import com.undercurrent.mapper.UserMapper;
import com.undercurrent.vo.ConversationVO;
import com.undercurrent.vo.DirectMessageVO;
import com.undercurrent.vo.UserProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MessageService {

    private static final int UNILATERAL_MESSAGE_LIMIT = 3;

    private final MessageMapper messageMapper;
    private final UserMapper userMapper;
    private final TrackMapper trackMapper;
    private final PostMapper postMapper;
    private final PostService postService;
    private final NotificationMapper notificationMapper;
    private final UserSettingsService settingsService;

    private static void requireUser(Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
    }

    private long requirePeerInConversation(Long convId, Long userId) {
        Map<String, Object> pair = messageMapper.selectConversationParticipants(convId);
        if (pair == null || pair.isEmpty()) {
            throw BusinessException.notFound("会话");
        }
        long userA = ((Number) pair.get("user_a")).longValue();
        long userB = ((Number) pair.get("user_b")).longValue();
        if (userId == userA) return userB;
        if (userId == userB) return userA;
        throw new BusinessException(403, "无权访问该会话");
    }

    public List<ConversationVO> listConversations(Long userId) {
        requireUser(userId);
        List<ConversationVO> list = messageMapper.selectConversations(userId);
        if (list.isEmpty()) return list;
        if (!settingsService.showOnlineStatus(userId)) {
            for (ConversationVO c : list) c.setPeerOnline(null);
            return list;
        }
        java.util.Set<Long> peerIds = new java.util.HashSet<>();
        for (ConversationVO c : list) {
            if (c.getPeer() != null && c.getPeer().getId() != null) peerIds.add(c.getPeer().getId());
        }
        Map<Long, Map<String, Object>> peerSettings = settingsService.loadMergedBatch(peerIds);
        java.util.Set<Long> visiblePeers = new java.util.HashSet<>();
        for (Long pid : peerIds) {
            Map<String, Object> s = peerSettings.get(pid);
            Object privacy = s == null ? null : s.get("privacy");
            if (!(privacy instanceof Map<?, ?> p && Boolean.FALSE.equals(p.get("showOnlineStatus")))) {
                visiblePeers.add(pid);
            }
        }
        java.util.Set<Long> online = settingsService.onlineUserIds(visiblePeers);
        for (ConversationVO c : list) {
            Long pid = c.getPeer() == null ? null : c.getPeer().getId();
            c.setPeerOnline(pid != null && visiblePeers.contains(pid) ? online.contains(pid) : null);
        }
        return list;
    }

    @Transactional
    public ConversationVO openConversation(Long userId, OpenConversationRequest req) {
        requireUser(userId);
        Long peerId = req.getPeerId();
        if (peerId == null && req.getHandle() != null && !req.getHandle().isBlank()) {
            UserProfileVO u = userMapper.selectByHandle(req.getHandle().trim(), userId);
            if (u == null) throw BusinessException.notFound("用户");
            peerId = u.getId();
        }
        if (peerId == null) {
            throw new BusinessException(400, "缺少对方账号或 ID");
        }
        if (peerId.equals(userId)) {
            throw new BusinessException(400, "不能给自己发私信");
        }
        if (userMapper.selectProfile(peerId, userId) == null) {
            throw BusinessException.notFound("用户");
        }
        if (messageMapper.countBlockEitherWay(userId, peerId) > 0) {
            throw new BusinessException(403, "当前无法与该用户发起私信");
        }
        enforceDmScope(userId, peerId);
        long a = Math.min(userId, peerId);
        long b = Math.max(userId, peerId);
        messageMapper.insertConversationIgnore(a, b);
        Long convId = messageMapper.selectConversationIdByPair(a, b);
        return messageMapper.selectConversationById(convId, userId);
    }

    public List<DirectMessageVO> listMessages(Long userId, Long convId, Long afterId, Long beforeId, int limit) {
        requireUser(userId);
        long peerId = requirePeerInConversation(convId, userId);
        int safeLimit = Math.min(100, Math.max(1, limit));
        List<DirectMessageVO> msgs;
        if (afterId != null && afterId > 0) {
            msgs = messageMapper.selectMessagesAfter(convId, afterId, safeLimit);
        } else if (beforeId != null && beforeId > 0) {
            msgs = messageMapper.selectMessagesBefore(convId, beforeId, safeLimit);
        } else {
            msgs = messageMapper.selectRecentMessages(convId, safeLimit);
        }
        boolean allowReceipts = settingsService.showReadReceipts(userId) && settingsService.showReadReceipts(peerId);
        if (!allowReceipts) {
            for (DirectMessageVO m : msgs) {
                if (userId.equals(m.getSenderId())) {
                    m.setRead(false);
                }
            }
        }
        return msgs;
    }

    private void enforceDmScope(Long senderId, Long peerId) {
        String scope = settingsService.dmScope(peerId);
        if ("none".equals(scope)) {
            throw new BusinessException(403, "对方已关闭私信");
        }
        if ("mutual".equals(scope)) {
            boolean mutual = messageMapper.countFollow(senderId, peerId) > 0
                    && messageMapper.countFollow(peerId, senderId) > 0;
            if (!mutual) {
                throw new BusinessException(403, "对方仅接受互关好友的私信");
            }
        }
    }

    @Transactional
    public DirectMessageVO sendMessage(Long userId, Long convId, SendMessageRequest req) {
        requireUser(userId);
        long peerId = requirePeerInConversation(convId, userId);
        if (messageMapper.countBlockEitherWay(userId, peerId) > 0) {
            throw new BusinessException(403, "当前无法向该用户发送消息");
        }
        enforceDmScope(userId, peerId);
        boolean mutual = messageMapper.countFollow(userId, peerId) > 0
                && messageMapper.countFollow(peerId, userId) > 0;
        if (!mutual && messageMapper.countMessagesBySender(convId, peerId) == 0) {
            int sentCount = messageMapper.countMessagesBySender(convId, userId);
            if (sentCount >= UNILATERAL_MESSAGE_LIMIT) {
                throw new BusinessException(403, "对方尚未回关，最多可发送 3 条消息，等待对方回复或互关后即可畅聊");
            }
        }
        String type = req.getMsgType() == null || req.getMsgType().isBlank() ? "text" : req.getMsgType().trim();
        String content = req.getContent() == null ? "" : req.getContent().trim();
        String mediaUrl = req.getMediaUrl() == null ? null : req.getMediaUrl().trim();
        Long trackId = req.getTrackId();
        Long postId = req.getPostId();
        Post forwardedPost = null;

        switch (type) {
            case "text" -> {
                if (content.isEmpty()) throw new BusinessException(400, "消息不能为空");
                if (content.length() > 1000) throw new BusinessException(400, "消息最多 1000 字");
                mediaUrl = null;
                trackId = null;
                postId = null;
            }
            case "image", "sticker" -> {
                boolean safe = mediaUrl != null
                        && (mediaUrl.startsWith("/post-images/") || mediaUrl.startsWith("/stickers/"))
                        && !mediaUrl.contains("..") && mediaUrl.length() <= 255;
                if (!safe) throw new BusinessException(400, "无效的媒体路径");
                content = "";
                trackId = null;
                postId = null;
            }
            case "track" -> {
                if (trackId == null || trackMapper.selectLikesCount(trackId) == null) {
                    throw BusinessException.notFound("作品");
                }
                mediaUrl = null;
                postId = null;
                if (content.length() > 1000) content = content.substring(0, 1000);
            }
            case "post" -> {
                Post target = postId == null ? null : postMapper.selectReplyMeta(postId);
                if (!postService.canView(target, userId)) {
                    throw BusinessException.notFound("帖子");
                }
                forwardedPost = target;
                mediaUrl = null;
                trackId = null;
                if (content.length() > 1000) content = content.substring(0, 1000);
            }
            default -> throw new BusinessException(400, "不支持的消息类型: " + type);
        }

        DirectMessageVO msg = new DirectMessageVO();
        msg.setConversationId(convId);
        msg.setSenderId(userId);
        msg.setContent(content);
        msg.setMsgType(type);
        msg.setMediaUrl(mediaUrl);
        msg.setTrackId(trackId);
        msg.setPostId(postId);
        messageMapper.insertMessage(msg);
        if ("post".equals(type) && postId != null) {
            postMapper.addRepostCount(postId, 1);
            if (forwardedPost != null && forwardedPost.getAuthorId() != null
                    && !userId.equals(forwardedPost.getAuthorId())
                    && settingsService.canNotify(forwardedPost.getAuthorId(), "repost")) {
                notificationMapper.insert(forwardedPost.getAuthorId(), userId, "repost",
                        "转发了你的帖子", "/post/" + postId);
            }
        }
        messageMapper.touchConversation(convId);
        return messageMapper.selectMessageById(msg.getId());
    }

    @Transactional
    public int markRead(Long userId, Long convId) {
        requireUser(userId);
        requirePeerInConversation(convId, userId);
        return messageMapper.markRead(convId, userId);
    }

    public int unreadCount(Long userId) {
        requireUser(userId);
        if (!settingsService.canNotify(userId, "dm")) return 0;
        return messageMapper.countUnread(userId);
    }
}
