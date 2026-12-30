package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.mapper.NotificationMapper;
import com.undercurrent.mapper.UserMapper;
import com.undercurrent.vo.NotificationPageVO;
import com.undercurrent.vo.NotificationVO;
import com.undercurrent.vo.UserProfileVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private static final Pattern POST_HREF = Pattern.compile("^/(?:post|posts|threads)/(\\d+)(?:$|[/?#])");
    private static final Pattern TRACK_HREF = Pattern.compile("^/track/(\\d+)(?:$|[/?#])");
    private static final Pattern MENTION_PATTERN = Pattern.compile("@([A-Za-z0-9._-]{2,32})");

    private final NotificationMapper notificationMapper;
    private final UserMapper userMapper;
    private final UserSettingsService settingsService;

    /** 解析正文里的 @handle 并写入提及通知（最多 5 个，自动去重并跳过自己与已通知过的目标用户） */
    public void notifyMentions(String body, Long actorId, Long excludeRecipientId, String actionBody, String href) {
        if (body == null || body.isBlank() || actorId == null) return;
        Matcher m = MENTION_PATTERN.matcher(body);
        Set<String> seen = new HashSet<>();
        while (m.find() && seen.size() < 5) {
            String handle = m.group(1);
            if (!seen.add(handle.toLowerCase(Locale.ROOT))) continue;
            UserProfileVO target = userMapper.selectByHandle(handle, actorId);
            if (target == null || actorId.equals(target.getId())) continue;
            if (excludeRecipientId != null && excludeRecipientId.equals(target.getId())) continue;
            if (settingsService.canNotify(target.getId(), "mention")) {
                notificationMapper.insert(target.getId(), actorId, "mention", actionBody, href);
            }
        }
    }

    public int unreadCount(Long recipientId) {
        if (recipientId == null) {
            throw new BusinessException(401, "请先登录");
        }
        return notificationMapper.countUnread(recipientId);
    }

    public NotificationPageVO list(Long recipientId, int page, int size) {
        if (recipientId == null) {
            throw new BusinessException(401, "请先登录");
        }
        int offset = Math.max(0, (page - 1) * size);
        List<NotificationVO> rows = notificationMapper.selectList(recipientId, offset, size);
        fillThumbUrls(rows);
        NotificationPageVO vo = new NotificationPageVO();
        vo.setList(rows);
        vo.setTotal(notificationMapper.countList(recipientId));
        vo.setUnreadCount(notificationMapper.countUnread(recipientId));
        return vo;
    }

    private void fillThumbUrls(List<NotificationVO> rows) {
        if (rows == null || rows.isEmpty()) return;
        Set<Long> postIds = new LinkedHashSet<>();
        Set<Long> trackIds = new LinkedHashSet<>();
        for (NotificationVO n : rows) {
            if ("follow".equals(n.getType()) || "system".equals(n.getType())) continue;
            String href = n.getHref();
            if (href == null || href.isBlank()) continue;
            Matcher pm = POST_HREF.matcher(href.trim());
            if (pm.find()) {
                postIds.add(Long.parseLong(pm.group(1)));
                continue;
            }
            Matcher tm = TRACK_HREF.matcher(href.trim());
            if (tm.find()) {
                trackIds.add(Long.parseLong(tm.group(1)));
            }
        }
        Map<Long, String> postThumbs = new LinkedHashMap<>();
        if (!postIds.isEmpty()) {
            for (Map<String, Object> m : notificationMapper.selectPostThumbs(new ArrayList<>(postIds))) {
                Long id = toLong(getCol(m, "id"));
                if (id == null) continue;
                String thumb = firstImage(getStr(m, "images"));
                if (thumb == null) thumb = firstImage(getStr(m, "image"));
                if (thumb == null) thumb = firstImage(getStr(m, "track_cover"));
                if (thumb != null) postThumbs.put(id, thumb);
            }
        }
        Map<Long, String> trackThumbs = new LinkedHashMap<>();
        if (!trackIds.isEmpty()) {
            for (Map<String, Object> m : notificationMapper.selectTrackThumbs(new ArrayList<>(trackIds))) {
                Long id = toLong(getCol(m, "id"));
                if (id == null) continue;
                String thumb = firstImage(getStr(m, "cover"));
                if (thumb != null) trackThumbs.put(id, thumb);
            }
        }
        for (NotificationVO n : rows) {
            if ("follow".equals(n.getType()) || "system".equals(n.getType())) continue;
            String href = n.getHref();
            if (href == null || href.isBlank()) continue;
            Matcher pm = POST_HREF.matcher(href.trim());
            if (pm.find()) {
                n.setThumbUrl(postThumbs.get(Long.parseLong(pm.group(1))));
                continue;
            }
            Matcher tm = TRACK_HREF.matcher(href.trim());
            if (tm.find()) {
                n.setThumbUrl(trackThumbs.get(Long.parseLong(tm.group(1))));
            }
        }
    }

    private static Object getCol(Map<String, Object> row, String key) {
        if (row.containsKey(key)) return row.get(key);
        String upper = key.toUpperCase(Locale.ROOT);
        if (row.containsKey(upper)) return row.get(upper);
        return row.get(key.toLowerCase(Locale.ROOT));
    }

    private static String getStr(Map<String, Object> row, String key) {
        Object v = getCol(row, key);
        return v == null ? null : String.valueOf(v);
    }

    private static Long toLong(Object v) {
        if (v instanceof Number num) return num.longValue();
        if (v instanceof String s && !s.isBlank()) {
            try { return Long.parseLong(s.trim()); } catch (NumberFormatException ignored) { return null; }
        }
        return null;
    }

    private static String firstImage(String raw) {
        if (raw == null || raw.isBlank()) return null;
        for (String part : raw.split(",")) {
            String s = part.trim();
            if (s.isEmpty()) continue;
            String low = s.toLowerCase(Locale.ROOT);
            if (low.endsWith(".mp4") || low.endsWith(".webm") || low.endsWith(".mov")) continue;
            return s;
        }
        return null;
    }

    @Transactional
    public void markRead(Long recipientId, Long id) {
        if (recipientId == null) {
            throw new BusinessException(401, "请先登录");
        }
        if (notificationMapper.existsOwned(recipientId, id) == 0) {
            throw BusinessException.notFound("通知");
        }
        notificationMapper.markRead(recipientId, id);
    }

    @Transactional
    public int markAllRead(Long recipientId) {
        if (recipientId == null) {
            throw new BusinessException(401, "请先登录");
        }
        return notificationMapper.markAllRead(recipientId);
    }
}
