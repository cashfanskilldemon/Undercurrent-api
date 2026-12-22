package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.dto.OpenConversationRequest;
import com.undercurrent.dto.SendMessageRequest;
import com.undercurrent.mapper.MessageMapper;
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

    private final MessageMapper messageMapper;
    private final UserMapper userMapper;
    private final TrackMapper trackMapper;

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
        return messageMapper.selectConversations(userId);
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
        long a = Math.min(userId, peerId);
        long b = Math.max(userId, peerId);
        messageMapper.insertConversationIgnore(a, b);
        Long convId = messageMapper.selectConversationIdByPair(a, b);
        return messageMapper.selectConversationById(convId, userId);
    }

    public List<DirectMessageVO> listMessages(Long userId, Long convId, Long afterId, int limit) {
        requireUser(userId);
        requirePeerInConversation(convId, userId);
        int safeLimit = Math.min(100, Math.max(1, limit));
        if (afterId != null && afterId > 0) {
            return messageMapper.selectMessagesAfter(convId, afterId, safeLimit);
        }
        return messageMapper.selectRecentMessages(convId, safeLimit);
    }

    @Transactional
    public DirectMessageVO sendMessage(Long userId, Long convId, SendMessageRequest req) {
        requireUser(userId);
        long peerId = requirePeerInConversation(convId, userId);
        if (messageMapper.countBlockEitherWay(userId, peerId) > 0) {
            throw new BusinessException(403, "当前无法向该用户发送消息");
        }
        String type = req.getMsgType() == null || req.getMsgType().isBlank() ? "text" : req.getMsgType().trim();
        String content = req.getContent() == null ? "" : req.getContent().trim();
        String mediaUrl = req.getMediaUrl() == null ? null : req.getMediaUrl().trim();
        Long trackId = req.getTrackId();

        switch (type) {
            case "text" -> {
                if (content.isEmpty()) throw new BusinessException(400, "消息不能为空");
                if (content.length() > 1000) throw new BusinessException(400, "消息最多 1000 字");
                mediaUrl = null;
                trackId = null;
            }
            case "image", "sticker" -> {
                boolean safe = mediaUrl != null
                        && (mediaUrl.startsWith("/post-images/") || mediaUrl.startsWith("/stickers/"))
                        && !mediaUrl.contains("..") && mediaUrl.length() <= 255;
                if (!safe) throw new BusinessException(400, "无效的媒体路径");
                content = "";
                trackId = null;
            }
            case "track" -> {
                if (trackId == null || trackMapper.selectLikesCount(trackId) == null) {
                    throw BusinessException.notFound("作品");
                }
                mediaUrl = null;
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
        messageMapper.insertMessage(msg);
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
        return messageMapper.countUnread(userId);
    }
}
