package com.undercurrent.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.undercurrent.common.BoundedTtlCache;
import com.undercurrent.common.BusinessException;
import com.undercurrent.mapper.UserMapper;
import com.undercurrent.vo.PostVO;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/** 统一管理用户设置、通知开关判定、标签/关键词过滤、活跃会话与私密账号关注申请 */
@Service
@RequiredArgsConstructor
public class UserSettingsService {

    private static final Pattern TIME_HH_MM = Pattern.compile("^([01]\\d|2[0-3]):[0-5]\\d$");
    private static final Set<String> VIS_SET = Set.of("public", "followers", "mutual", "private");
    private static final Set<String> REPLY_SET = Set.of("anyone", "followers", "mutual", "following", "mentioned");
    private static final Set<String> DM_SET = Set.of("anyone", "mutual", "none");
    private static final Set<String> EXT_NOTIFY_KEYS = Set.of("repost", "mention", "dm", "poll", "collection", "system");

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final UserMapper userMapper;

    /** 有界会话状态缓存（30s TTL，踢下线/登出主动失效），避免每个 HTTP 请求查库验 session */
    private final BoundedTtlCache<String, Boolean> sessionValidCache = new BoundedTtlCache<>(10_000);
    /** 有界 last_active_at 节流缓存（60s），避免写放大与无界 Map 泄漏 */
    private final BoundedTtlCache<String, Boolean> sessionTouchCache = new BoundedTtlCache<>(10_000);
    /** 有界用户设置 JSON 缓存（60s TTL，保存设置时主动失效） */
    private final BoundedTtlCache<Long, String> settingsJsonCache = new BoundedTtlCache<>(5_000);
    /** 异步刷新 last_active_at，不阻塞业务请求线程 */
    private final ExecutorService touchExecutor = new ThreadPoolExecutor(
            1, 2, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(512),
            r -> {
                Thread t = new Thread(r, "session-touch");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.DiscardPolicy());

    @PreDestroy
    public void shutdown() {
        touchExecutor.shutdownNow();
    }

    public Map<String, Object> getSettingsForApi(Long userId) {
        Map<String, Object> out = loadMerged(userId);
        List<String> emails = jdbcTemplate.query(
                "SELECT email FROM app_user WHERE id = ?",
                (rs, n) -> rs.getString(1),
                userId);
        out.put("accountEmail", emails.isEmpty() ? null : maskEmail(emails.get(0)));
        return out;
    }

    public Map<String, Object> loadMerged(Long userId) {
        if (userId == null) return defaultSettings();
        String json = settingsJsonCache.get(userId);
        if (json == null) {
            List<String> rows = jdbcTemplate.query(
                    "SELECT settings_json FROM user_settings WHERE user_id = ?",
                    (rs, n) -> rs.getString(1),
                    userId);
            json = (rows.isEmpty() || rows.get(0) == null || rows.get(0).isBlank()) ? "{}" : rows.get(0);
            settingsJsonCache.put(userId, json, 60_000L);
        }
        return parseSettingsJson(json);
    }

    /** 批量加载多用户设置（消除会话列表/推荐用户 N+1 查询） */
    public Map<Long, Map<String, Object>> loadMergedBatch(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return Collections.emptyMap();
        Map<Long, Map<String, Object>> result = new HashMap<>(userIds.size());
        List<Long> missing = new ArrayList<>();
        for (Long uid : userIds) {
            if (uid == null) continue;
            String cached = settingsJsonCache.get(uid);
            if (cached != null) result.put(uid, parseSettingsJson(cached));
            else missing.add(uid);
        }
        if (!missing.isEmpty()) {
            String ph = String.join(",", Collections.nCopies(missing.size(), "?"));
            Map<Long, String> loaded = new HashMap<>();
            jdbcTemplate.query(
                    "SELECT user_id, settings_json FROM user_settings WHERE user_id IN (" + ph + ")",
                    rs -> {
                        String raw = rs.getString("settings_json");
                        loaded.put(rs.getLong("user_id"), raw == null || raw.isBlank() ? "{}" : raw);
                    },
                    missing.toArray());
            for (Long uid : missing) {
                String json = loaded.getOrDefault(uid, "{}");
                settingsJsonCache.put(uid, json, 60_000L);
                result.put(uid, parseSettingsJson(json));
            }
        }
        return result;
    }

    private Map<String, Object> parseSettingsJson(String json) {
        Map<String, Object> merged = defaultSettings();
        if (json == null || json.isBlank() || "{}".equals(json)) return merged;
        try {
            Map<String, Object> saved = objectMapper.readValue(json, new TypeReference<>() {});
            applyPrivacyPatch(asSection(merged, "privacy"), asMap(saved.get("privacy")));
            applyModerationPatch(asSection(merged, "moderation"), asMap(saved.get("moderation")));
            applyNotificationsPatch(asSection(merged, "notifications"), asMap(saved.get("notifications")));
            applyCreatorPatch(asSection(merged, "creator"), asMap(saved.get("creator")));
        } catch (Exception ignored) {
            // JSON 损坏时安全回退默认值
        }
        return merged;
    }

    @Transactional
    public Map<String, Object> update(Long userId, Map<String, Object> patch) {
        Map<String, Object> merged = loadMerged(userId);
        if (patch != null) {
            applyPrivacyPatch(asSection(merged, "privacy"), asMap(patch.get("privacy")));
            applyModerationPatch(asSection(merged, "moderation"), asMap(patch.get("moderation")));
            applyNotificationsPatch(asSection(merged, "notifications"), asMap(patch.get("notifications")));
            applyCreatorPatch(asSection(merged, "creator"), asMap(patch.get("creator")));
        }
        try {
            String json = objectMapper.writeValueAsString(merged);
            int updated = jdbcTemplate.update(
                    "UPDATE user_settings SET settings_json = ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?",
                    json, userId);
            if (updated == 0) {
                try {
                    jdbcTemplate.update(
                            "INSERT INTO user_settings (user_id, settings_json, updated_at) VALUES (?, ?, CURRENT_TIMESTAMP)",
                            userId, json);
                } catch (DuplicateKeyException e) {
                    jdbcTemplate.update(
                            "UPDATE user_settings SET settings_json = ?, updated_at = CURRENT_TIMESTAMP WHERE user_id = ?",
                            json, userId);
                }
            }
            settingsJsonCache.put(userId, json, 60_000L);
        } catch (Exception e) {
            throw new BusinessException(500, "保存设置失败");
        }
        return merged;
    }

    public Map<String, Object> privacy(Long userId) {
        return asSection(loadMerged(userId), "privacy");
    }

    public boolean isPrivateAccount(Long userId) {
        return Boolean.TRUE.equals(privacy(userId).get("privateAccount"));
    }

    public boolean allowDiscovery(Long userId) {
        return !Boolean.FALSE.equals(privacy(userId).get("allowDiscovery"));
    }

    public boolean hideFollowLists(Long userId) {
        return Boolean.TRUE.equals(privacy(userId).get("hideFollowLists"));
    }

    public boolean allowRepost(Long userId) {
        return !Boolean.FALSE.equals(privacy(userId).get("allowRepost"));
    }

    public boolean showReadReceipts(Long userId) {
        return !Boolean.FALSE.equals(privacy(userId).get("showReadReceipts"));
    }

    public boolean showOnlineStatus(Long userId) {
        return !Boolean.FALSE.equals(privacy(userId).get("showOnlineStatus"));
    }

    public String dmScope(Long userId) {
        Object v = privacy(userId).get("dmScope");
        return v instanceof String s ? s : "anyone";
    }

    /** 统一通知判定：like/reply/follow 读 app_user.muted_notify，其余读 user_settings.notifications */
    public boolean canNotify(Long recipientId, String type) {
        if (recipientId == null || type == null) return false;
        if ("like".equals(type) || "reply".equals(type) || "follow".equals(type)) {
            String raw = userMapper.selectMutedNotify(recipientId);
            String padded = "," + (raw == null ? "" : raw) + ",";
            return !padded.contains("," + type + ",");
        }
        if (EXT_NOTIFY_KEYS.contains(type)) {
            Map<String, Object> notif = asSection(loadMerged(recipientId), "notifications");
            return !Boolean.FALSE.equals(notif.get(type));
        }
        return true;
    }

    /** 信息流过滤：匹配已屏蔽标签或关键词的帖子（作者本人帖子不过滤） */
    public List<PostVO> filterPostsForViewer(Long viewerId, List<PostVO> posts) {
        if (viewerId == null || posts == null || posts.isEmpty()) return posts;
        Map<String, Object> mod = asSection(loadMerged(viewerId), "moderation");
        List<String> tags = toLowerList(mod.get("mutedTags"));
        List<String> kws = toLowerList(mod.get("mutedKeywords"));
        if (tags.isEmpty() && kws.isEmpty()) return posts;

        List<PostVO> out = new ArrayList<>(posts.size());
        for (PostVO p : posts) {
            if (p.getAuthor() != null && viewerId.equals(p.getAuthor().getId())) {
                out.add(p);
                continue;
            }
            boolean blocked = false;
            if (!tags.isEmpty() && p.getTags() != null) {
                for (String t : p.getTags()) {
                    if (t != null && tags.contains(t.trim().toLowerCase(Locale.ROOT))) {
                        blocked = true;
                        break;
                    }
                }
            }
            if (!blocked && !kws.isEmpty() && p.getBody() != null) {
                String bodyLower = p.getBody().toLowerCase(Locale.ROOT);
                for (String kw : kws) {
                    if (bodyLower.contains(kw)) {
                        blocked = true;
                        break;
                    }
                }
            }
            if (!blocked) out.add(p);
        }
        return out;
    }

    // ---- 真实活跃会话 ----

    public void createSession(Long userId, String tokenId, String userAgent, String ip) {
        if (userId == null || tokenId == null || tokenId.isBlank()) return;
        String[] parsed = parseUa(userAgent);
        String safeIp = ip != null && ip.length() > 64 ? ip.substring(0, 64) : ip;
        jdbcTemplate.update(
                "INSERT INTO user_session (user_id, token_id, browser, os, ip, last_active_at, revoked) " +
                        "VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP, 0)",
                userId, tokenId, parsed[0], parsed[1], safeIp);
        sessionValidCache.put(tokenId, Boolean.TRUE, 30_000L);
        sessionTouchCache.put(tokenId, Boolean.TRUE, 60_000L);
    }

    public boolean verifyAndTouchSession(String tokenId) {
        if (tokenId == null || tokenId.isBlank()) return true; // 兼容历史无 jti token
        Boolean valid = sessionValidCache.get(tokenId);
        if (valid == null) {
            List<Integer> rows = jdbcTemplate.query(
                    "SELECT revoked FROM user_session WHERE token_id = ?",
                    (rs, n) -> rs.getInt(1),
                    tokenId);
            valid = rows.isEmpty() || rows.get(0) == 0;
            sessionValidCache.put(tokenId, valid, 30_000L);
        }
        if (!valid) return false;
        if (sessionTouchCache.get(tokenId) == null) {
            sessionTouchCache.put(tokenId, Boolean.TRUE, 60_000L);
            touchExecutor.execute(() -> {
                try {
                    jdbcTemplate.update(
                            "UPDATE user_session SET last_active_at = CURRENT_TIMESTAMP WHERE token_id = ?",
                            tokenId);
                } catch (Exception ignored) {
                    // 异步活跃时间刷新失败不影响业务请求
                }
            });
        }
        return true;
    }

    public List<Map<String, Object>> listSessions(Long userId, String currentTokenId) {
        return jdbcTemplate.query(
                "SELECT id, token_id, browser, os, ip, last_active_at " +
                        "FROM user_session WHERE user_id = ? AND revoked = 0 " +
                        "ORDER BY last_active_at DESC LIMIT 20",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    String tid = rs.getString("token_id");
                    m.put("id", rs.getLong("id"));
                    m.put("browser", rs.getString("browser"));
                    m.put("os", rs.getString("os"));
                    m.put("ip", rs.getString("ip"));
                    m.put("lastActiveAt", String.valueOf(rs.getTimestamp("last_active_at")));
                    m.put("current", currentTokenId != null && currentTokenId.equals(tid));
                    return m;
                },
                userId);
    }

    public void revokeSession(Long userId, Long sessionId) {
        List<String> rows = jdbcTemplate.query(
                "SELECT token_id FROM user_session WHERE id = ? AND user_id = ?",
                (rs, n) -> rs.getString(1),
                sessionId, userId);
        if (rows.isEmpty()) throw BusinessException.notFound("会话");
        jdbcTemplate.update(
                "UPDATE user_session SET revoked = 1 WHERE id = ? AND user_id = ?",
                sessionId, userId);
        sessionValidCache.put(rows.get(0), Boolean.FALSE, 60_000L);
        sessionTouchCache.remove(rows.get(0));
    }

    public void revokeByTokenId(String tokenId) {
        if (tokenId == null || tokenId.isBlank()) return;
        jdbcTemplate.update("UPDATE user_session SET revoked = 1 WHERE token_id = ?", tokenId);
        sessionValidCache.put(tokenId, Boolean.FALSE, 60_000L);
        sessionTouchCache.remove(tokenId);
    }

    public boolean isOnlineNow(Long userId) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM user_session WHERE user_id = ? AND revoked = 0 AND last_active_at >= ?",
                Integer.class,
                userId, java.sql.Timestamp.valueOf(LocalDateTime.now().minusMinutes(5)));
        return cnt != null && cnt > 0;
    }

    /** 批量查询在线用户（消除会话列表 N+1） */
    public Set<Long> onlineUserIds(Set<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) return Collections.emptySet();
        String ph = String.join(",", Collections.nCopies(userIds.size(), "?"));
        List<Object> params = new ArrayList<>(userIds.size() + 1);
        params.addAll(userIds);
        params.add(java.sql.Timestamp.valueOf(LocalDateTime.now().minusMinutes(5)));
        List<Long> ids = jdbcTemplate.query(
                "SELECT DISTINCT user_id FROM user_session WHERE user_id IN (" + ph + ") AND revoked = 0 AND last_active_at >= ?",
                (rs, n) -> rs.getLong(1),
                params.toArray());
        return new HashSet<>(ids);
    }

    // ---- 私密账号关注申请 ----

    public boolean hasFollowRequest(Long requesterId, Long targetId) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM follow_request WHERE requester_id = ? AND target_id = ?",
                Integer.class, requesterId, targetId);
        return cnt != null && cnt > 0;
    }

    public void upsertFollowRequest(Long requesterId, Long targetId) {
        try {
            jdbcTemplate.update(
                    "INSERT INTO follow_request (requester_id, target_id, created_at) VALUES (?, ?, CURRENT_TIMESTAMP)",
                    requesterId, targetId);
        } catch (DuplicateKeyException ignored) {
            // 已存在关注申请时保持幂等
        }
    }

    public void deleteFollowRequest(Long requesterId, Long targetId) {
        jdbcTemplate.update("DELETE FROM follow_request WHERE requester_id = ? AND target_id = ?", requesterId, targetId);
    }

    public List<Map<String, Object>> listFollowRequests(Long targetId) {
        return jdbcTemplate.query(
                "SELECT u.id, u.nickname, u.handle, u.avatar_hue, u.avatar, fr.created_at " +
                        "FROM follow_request fr JOIN app_user u ON u.id = fr.requester_id " +
                        "WHERE fr.target_id = ? AND u.status = 1 ORDER BY fr.created_at DESC LIMIT 50",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("name", rs.getString("nickname"));
                    m.put("handle", rs.getString("handle"));
                    m.put("hue", rs.getInt("avatar_hue"));
                    m.put("avatar", rs.getString("avatar"));
                    m.put("createdAt", String.valueOf(rs.getTimestamp("created_at")));
                    return m;
                },
                targetId);
    }

    private Map<String, Object> defaultSettings() {
        Map<String, Object> root = new LinkedHashMap<>();

        Map<String, Object> privacy = new LinkedHashMap<>();
        privacy.put("privateAccount", false);
        privacy.put("defaultVisibility", "public");
        privacy.put("defaultReplyScope", "anyone");
        privacy.put("defaultHideCounts", false);
        privacy.put("allowRepost", true);
        privacy.put("dmScope", "anyone");
        privacy.put("showOnlineStatus", true);
        privacy.put("showReadReceipts", true);
        privacy.put("hideFollowLists", false);
        privacy.put("allowDiscovery", true);
        root.put("privacy", privacy);

        Map<String, Object> moderation = new LinkedHashMap<>();
        moderation.put("mutedTags", new ArrayList<String>());
        moderation.put("mutedKeywords", new ArrayList<String>());
        root.put("moderation", moderation);

        Map<String, Object> notifications = new LinkedHashMap<>();
        notifications.put("repost", true);
        notifications.put("mention", true);
        notifications.put("dm", true);
        notifications.put("poll", true);
        notifications.put("collection", true);
        notifications.put("system", true);
        notifications.put("quietEnabled", false);
        notifications.put("quietStart", "23:00");
        notifications.put("quietEnd", "08:00");
        notifications.put("desktopNotify", false);
        root.put("notifications", notifications);

        Map<String, Object> creator = new LinkedHashMap<>();
        creator.put("defaultAttachTime", true);
        root.put("creator", creator);

        return root;
    }

    private void applyPrivacyPatch(Map<String, Object> dst, Map<String, Object> src) {
        if (src == null) return;
        putBool(dst, src, "privateAccount");
        putEnum(dst, src, "defaultVisibility", VIS_SET);
        putEnum(dst, src, "defaultReplyScope", REPLY_SET);
        putBool(dst, src, "defaultHideCounts");
        putBool(dst, src, "allowRepost");
        putEnum(dst, src, "dmScope", DM_SET);
        putBool(dst, src, "showOnlineStatus");
        putBool(dst, src, "showReadReceipts");
        putBool(dst, src, "hideFollowLists");
        putBool(dst, src, "allowDiscovery");
    }

    private void applyModerationPatch(Map<String, Object> dst, Map<String, Object> src) {
        if (src == null) return;
        if (src.get("mutedTags") instanceof List<?> rawTags) {
            dst.put("mutedTags", cleanStringList(rawTags, true));
        }
        if (src.get("mutedKeywords") instanceof List<?> rawList) {
            dst.put("mutedKeywords", cleanStringList(rawList, false));
        }
    }

    private void applyNotificationsPatch(Map<String, Object> dst, Map<String, Object> src) {
        if (src == null) return;
        for (String k : List.of("repost", "mention", "dm", "poll", "collection", "system", "quietEnabled", "desktopNotify")) {
            putBool(dst, src, k);
        }
        putTime(dst, src, "quietStart");
        putTime(dst, src, "quietEnd");
    }

    private void applyCreatorPatch(Map<String, Object> dst, Map<String, Object> src) {
        if (src == null) return;
        putBool(dst, src, "defaultAttachTime");
    }

    private static List<String> cleanStringList(List<?> raw, boolean stripHash) {
        Set<String> clean = new LinkedHashSet<>();
        for (Object item : raw) {
            if (item == null) continue;
            String s = String.valueOf(item).trim();
            if (stripHash) {
                while (s.startsWith("#")) s = s.substring(1).trim();
            }
            if (s.isEmpty()) continue;
            if (s.length() > 32) s = s.substring(0, 32);
            clean.add(s);
            if (clean.size() >= 50) break;
        }
        return new ArrayList<>(clean);
    }

    private static List<String> toLowerList(Object obj) {
        if (!(obj instanceof List<?> list) || list.isEmpty()) return List.of();
        List<String> out = new ArrayList<>(list.size());
        for (Object item : list) {
            if (item != null) {
                String s = String.valueOf(item).trim().toLowerCase(Locale.ROOT);
                if (!s.isEmpty()) out.add(s);
            }
        }
        return out;
    }

    private static String[] parseUa(String ua) {
        if (ua == null || ua.isBlank()) return new String[]{"Web 浏览器", "未知系统"};
        String browser = ua.contains("Edg/") ? "Edge"
                : ua.contains("Chrome/") ? "Chrome"
                : ua.contains("Firefox/") ? "Firefox"
                : ua.contains("Safari/") ? "Safari"
                : "Web 浏览器";
        String os = ua.contains("Windows") ? "Windows"
                : ua.contains("Mac OS") ? "macOS"
                : ua.contains("Android") ? "Android"
                : (ua.contains("iPhone") || ua.contains("iPad")) ? "iOS"
                : ua.contains("Linux") ? "Linux"
                : "未知系统";
        return new String[]{browser, os};
    }

    private static String maskEmail(String email) {
        if (email == null || email.isBlank()) return null;
        int at = email.indexOf('@');
        if (at <= 0) return email;
        String local = email.substring(0, at);
        String domain = email.substring(at);
        if (local.length() <= 2) return local.charAt(0) + "***" + domain;
        return local.substring(0, 2) + "***" + domain;
    }

    private static void putBool(Map<String, Object> dst, Map<String, Object> src, String key) {
        if (src.get(key) instanceof Boolean b) dst.put(key, b);
    }

    private static void putEnum(Map<String, Object> dst, Map<String, Object> src, String key, Set<String> allowed) {
        if (src.get(key) instanceof String s && allowed.contains(s)) dst.put(key, s);
    }

    private static void putTime(Map<String, Object> dst, Map<String, Object> src, String key) {
        if (src.get(key) instanceof String s && TIME_HH_MM.matcher(s).matches()) dst.put(key, s);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asSection(Map<String, Object> root, String key) {
        return (Map<String, Object>) root.get(key);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object obj) {
        return obj instanceof Map<?, ?> m ? (Map<String, Object>) m : null;
    }
}
