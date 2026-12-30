package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 歌手与歌曲评分榜：贝叶斯加权分、-10~+10 打分、站外歌曲自动入库、评论与点赞（兼容 MySQL 与 H2） */
@Service
@RequiredArgsConstructor
public class RatingService {

    public static final double BAYES_M = 5.0;
    /** 冷启动总票数低于该阈值时使用对称中性先验 0，避免少数评分互相拉扯 */
    private static final int PRIOR_MIN_VOTES = 50;
    private static final Set<String> VALID_TYPES = Set.of("artist", "track", "song");
    private static final Set<String> COMMENT_TYPES = Set.of("artist", "song");

    private final JdbcTemplate jdbcTemplate;
    private final ExternalMusicSearchService externalSearchService;

    private record VoteStat(int count, double sum) {}

    // ---- 榜单列表 ----

    /** 歌手评分榜（shortcut: 全量聚合排序适合当前 ~550 位艺人，过万后下推 SQL 分页） */
    public Map<String, Object> listArtists(String q, String sort, int page, int size, Long viewerId) {
        String rawQ = q == null ? "" : q.trim();
        String kw = rawQ.toLowerCase(Locale.ROOT);
        boolean asc = "asc".equalsIgnoreCase(sort);

        // 搜索 ≥2 字时自动去网易云匹配有真实头像的歌手并去重入库
        Map<Long, Integer> matchedNeOrder = new HashMap<>();
        if (kw.length() >= 2 && page == 1) {
            ExternalMusicSearchService.ArtistSearchBundle bundle = externalSearchService.searchNeteaseArtists(rawQ);
            upsertExternalArtists(bundle.artists());
            for (int i = 0; i < bundle.artists().size(); i++) {
                matchedNeOrder.putIfAbsent(bundle.artists().get(i).neteaseId(), i);
            }
        }

        Map<Long, VoteStat> stats = loadVoteStats("artist");
        double globalAvg = calcGlobalAvg(stats);
        Map<Long, Integer> comments = loadCommentCounts("artist");
        Map<Long, Integer> myScores = loadMyScores("artist", viewerId);

        List<Map<String, Object>> rows = jdbcTemplate.query(
                "SELECT id, netease_id, name, alias, avatar, bio, music_size, album_size FROM artist",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("_neId", rs.getLong("netease_id"));
                    m.put("name", rs.getString("name"));
                    m.put("alias", rs.getString("alias"));
                    m.put("avatar", rs.getString("avatar"));
                    m.put("bio", rs.getString("bio"));
                    m.put("musicSize", rs.getInt("music_size"));
                    m.put("albumSize", rs.getInt("album_size"));
                    return m;
                });

        List<Map<String, Object>> filtered = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Long neId = (Long) r.remove("_neId");
            String name = String.valueOf(r.get("name"));
            String nameLower = name.toLowerCase(Locale.ROOT);
            String alias = r.get("alias") == null ? "" : String.valueOf(r.get("alias"));
            String aliasLower = alias.toLowerCase(Locale.ROOT);
            Long id = (Long) r.get("id");
            VoteStat st = stats.get(id);
            int vc = st == null ? 0 : st.count();
            // 屏蔽历史遗留的默认剪影/无头像未评分歌手
            if (!kw.isEmpty() && vc == 0 && isMissingOrDefaultAvatar((String) r.get("avatar"))) {
                continue;
            }
            if (!kw.isEmpty()
                    && !matchedNeOrder.containsKey(neId)
                    && !nameLower.contains(kw)
                    && !aliasLower.contains(kw)) {
                continue;
            }
            Double avg = vc == 0 ? null : round1(st.sum() / vc);
            Double weighted = vc == 0 ? null : round1(weightedScore(st.sum() / vc, vc, globalAvg));
            r.put("targetType", "artist");
            r.put("voteCount", vc);
            r.put("avgScore", avg);
            r.put("weightedScore", weighted);
            r.put("commentCount", comments.getOrDefault(id, 0));
            r.put("myScore", myScores.get(id));
            if (!kw.isEmpty()) {
                r.put("_rel", artistMatchTier(nameLower, aliasLower, kw));
                r.put("_neOrd", matchedNeOrder.getOrDefault(neId, 9999));
            }
            filtered.add(r);
        }

        Comparator<Map<String, Object>> cmp = (a, b) -> {
            if (!kw.isEmpty()) {
                // 搜索态相关性优先：完全匹配 > 前缀匹配 > 包含匹配 > 网易云顺序
                int ra = (Integer) a.get("_rel");
                int rb = (Integer) b.get("_rel");
                if (ra != rb) return Integer.compare(ra, rb);
                int oa = (Integer) a.get("_neOrd");
                int ob = (Integer) b.get("_neOrd");
                if (oa != ob) return Integer.compare(oa, ob);
            }
            int va = (Integer) a.get("voteCount");
            int vb = (Integer) b.get("voteCount");
            if ((va > 0) != (vb > 0)) return va > 0 ? -1 : 1;
            if (va > 0) {
                double wa = (Double) a.get("weightedScore");
                double wb = (Double) b.get("weightedScore");
                int c = asc ? Double.compare(wa, wb) : Double.compare(wb, wa);
                if (c != 0) return c;
                int vc = Integer.compare(vb, va);
                if (vc != 0) return vc;
            } else {
                int cc = Integer.compare((Integer) b.get("commentCount"), (Integer) a.get("commentCount"));
                if (cc != 0) return cc;
                int mc = Integer.compare((Integer) b.get("musicSize"), (Integer) a.get("musicSize"));
                if (mc != 0) return mc;
            }
            return Long.compare((Long) a.get("id"), (Long) b.get("id"));
        };
        filtered.sort(cmp);
        if (!kw.isEmpty()) {
            for (Map<String, Object> r : filtered) {
                r.remove("_rel");
                r.remove("_neOrd");
            }
        }

        Map<String, Object> out = paginate(filtered, page, size, globalAvg, null);
        if (kw.isEmpty() && page == 1 && stats.isEmpty()) {
            out.put("suggested", loadSuggestedArtists(viewerId, filtered, 12));
        }
        return out;
    }

    /** 按注册引导选的艺人 / 流派分类挑示例歌手（空评分态展示，跳过引导时按热度兜底） */
    private List<Map<String, Object>> loadSuggestedArtists(
            Long viewerId, List<Map<String, Object>> allArtists, int limit) {
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> r : allArtists) {
            byId.put((Long) r.get("id"), r);
        }
        List<Long> pickedIds = pickSuggestedArtistIds(viewerId, byId.keySet(), limit);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Long aid : pickedIds) {
            result.add(byId.get(aid));
        }
        return result;
    }

    private List<Long> pickSuggestedArtistIds(Long viewerId, Set<Long> validIds, int limit) {
        List<Long> pickedIds = new ArrayList<>();
        java.util.LinkedHashSet<Long> seen = new java.util.LinkedHashSet<>();

        if (viewerId != null) {
            List<String> artistRefs = jdbcTemplate.query(
                    "SELECT ref FROM user_interest WHERE user_id = ? AND kind = 'artist' ORDER BY id",
                    (rs, n) -> rs.getString(1), viewerId);
            for (String ref : artistRefs) {
                try {
                    Long aid = Long.valueOf(ref);
                    if (validIds.contains(aid) && seen.add(aid)) pickedIds.add(aid);
                    if (pickedIds.size() >= limit) break;
                } catch (NumberFormatException ignored) {}
            }

            if (pickedIds.size() < limit) {
                List<String> genreNames = jdbcTemplate.query(
                        "SELECT ref FROM user_interest WHERE user_id = ? AND kind = 'genre' ORDER BY id",
                        (rs, n) -> rs.getString(1), viewerId);
                if (!genreNames.isEmpty()) {
                    String gPlaceholders = String.join(",", Collections.nCopies(genreNames.size(), "?"));
                    List<String> cats = jdbcTemplate.query(
                            "SELECT DISTINCT category FROM genre WHERE name IN (" + gPlaceholders + ") AND category IS NOT NULL AND category <> ''",
                            (rs, n) -> rs.getString(1), genreNames.toArray());
                    if (!cats.isEmpty()) {
                        String cPlaceholders = String.join(",", Collections.nCopies(cats.size(), "?"));
                        List<Long> catArtistIds = jdbcTemplate.query(
                                "SELECT DISTINCT a.id, ag.sort_order, a.music_size FROM artist a " +
                                        "JOIN artist_genre ag ON ag.artist_id = a.id " +
                                        "WHERE ag.category IN (" + cPlaceholders + ") " +
                                        "ORDER BY ag.sort_order ASC, a.music_size DESC, a.id ASC",
                                (rs, n) -> rs.getLong("id"), cats.toArray());
                        for (Long aid : catArtistIds) {
                            if (validIds.contains(aid) && seen.add(aid)) pickedIds.add(aid);
                            if (pickedIds.size() >= limit) break;
                        }
                    }
                }
            }
        }

        // 用户跳过引导或命中不足时，按艺人分类序与作品数兜底
        if (pickedIds.size() < limit) {
            List<Long> fallbackIds = jdbcTemplate.query(
                    "SELECT a.id FROM artist a " +
                            "LEFT JOIN artist_genre ag ON ag.artist_id = a.id " +
                            "GROUP BY a.id, a.music_size " +
                            "ORDER BY COALESCE(MIN(ag.sort_order), 9999) ASC, a.music_size DESC, a.id ASC",
                    (rs, n) -> rs.getLong("id"));
            for (Long aid : fallbackIds) {
                if (validIds.contains(aid) && seen.add(aid)) pickedIds.add(aid);
                if (pickedIds.size() >= limit) break;
            }
        }
        return pickedIds;
    }

    private void upsertExternalArtists(List<ExternalMusicSearchService.ExternalArtist> artists) {
        if (artists == null || artists.isEmpty()) return;
        for (ExternalMusicSearchService.ExternalArtist a : artists) {
            if (isMissingOrDefaultAvatar(a.avatar())) continue;
            try {
                Integer exists = jdbcTemplate.queryForObject(
                        "SELECT COUNT(*) FROM artist WHERE netease_id = ?",
                        Integer.class, a.neteaseId());
                if (exists != null && exists > 0) continue;
                jdbcTemplate.update(
                        "INSERT INTO artist (netease_id, name, alias, avatar, bio, music_size, album_size) " +
                                "VALUES (?, ?, ?, ?, NULL, ?, ?)",
                        a.neteaseId(), a.name(), a.alias(), a.avatar(), a.musicSize(), a.albumSize());
            } catch (DuplicateKeyException ignored) {
                // 并发搜索同一歌手时忽略重复插入
            }
        }
    }

    private static boolean isMissingOrDefaultAvatar(String avatar) {
        return avatar == null || avatar.isBlank() || avatar.contains("5639395138885805");
    }

    private static int artistMatchTier(String nameLower, String aliasLower, String kw) {
        if (nameLower.equals(kw) || aliasLower.equals(kw)) return 0;
        if (nameLower.startsWith(kw) || aliasLower.startsWith(kw)) return 1;
        if (nameLower.contains(kw) || aliasLower.contains(kw)) return 2;
        return 3;
    }

    /** 歌曲评分榜：合并站内 track 与站外 rated_song；搜索关键词 ≥2 字时自动检索网易云/Spotify 并去重入库 */
    public Map<String, Object> listTracks(String q, String sort, int page, int size, Long viewerId) {
        String rawQ = q == null ? "" : q.trim();
        String kw = rawQ.toLowerCase(Locale.ROOT);
        boolean asc = "asc".equalsIgnoreCase(sort);

        Map<String, Object> externalMeta = null;
        if (kw.length() >= 2 && page == 1) {
            ExternalMusicSearchService.SearchBundle bundle = externalSearchService.searchAll(rawQ);
            int ingested = upsertExternalTracks(bundle.tracks(), viewerId);
            externalMeta = externalSearchService.externalMeta(bundle, ingested);
        }

        Map<Long, VoteStat> trackStats = loadVoteStats("track");
        Map<Long, VoteStat> songStats = loadVoteStats("song");
        double globalAvg = calcCombinedGlobalAvg(trackStats, songStats);
        Map<Long, Integer> songComments = loadCommentCounts("song");
        Map<Long, Integer> myTrackScores = loadMyScores("track", viewerId);
        Map<Long, Integer> mySongScores = loadMyScores("song", viewerId);

        List<Map<String, Object>> combined = new ArrayList<>();

        List<Map<String, Object>> localRows = jdbcTemplate.query(
                "SELECT t.id, t.title, u.nickname AS artist_name, t.cover, t.duration_sec, t.comments_count " +
                        "FROM track t JOIN app_user u ON u.id = t.artist_id",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("targetType", "track");
                    m.put("source", "local");
                    m.put("id", rs.getLong("id"));
                    m.put("title", rs.getString("title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("albumName", null);
                    m.put("cover", rs.getString("cover"));
                    m.put("durationSec", rs.getInt("duration_sec"));
                    m.put("externalUrl", null);
                    m.put("commentCount", rs.getInt("comments_count"));
                    return m;
                });

        for (Map<String, Object> r : localRows) {
            if (!matchesQuery(r, kw)) continue;
            Long id = (Long) r.get("id");
            applyStats(r, trackStats.get(id), globalAvg, myTrackScores.get(id));
            combined.add(r);
        }

        List<Map<String, Object>> extRows = jdbcTemplate.query(
                "SELECT id, source, title, artist_name, album_name, cover_url, duration_sec, external_url FROM rated_song",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("targetType", "song");
                    m.put("source", rs.getString("source"));
                    m.put("id", rs.getLong("id"));
                    m.put("title", rs.getString("title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("albumName", rs.getString("album_name"));
                    m.put("cover", rs.getString("cover_url"));
                    m.put("durationSec", rs.getInt("duration_sec"));
                    m.put("externalUrl", rs.getString("external_url"));
                    return m;
                });

        for (Map<String, Object> r : extRows) {
            if (!matchesQuery(r, kw)) continue;
            Long id = (Long) r.get("id");
            r.put("commentCount", songComments.getOrDefault(id, 0));
            applyStats(r, songStats.get(id), globalAvg, mySongScores.get(id));
            combined.add(r);
        }

        Comparator<Map<String, Object>> cmp = (a, b) -> {
            int va = (Integer) a.get("voteCount");
            int vb = (Integer) b.get("voteCount");
            if ((va > 0) != (vb > 0)) return va > 0 ? -1 : 1;
            if (va > 0) {
                double wa = (Double) a.get("weightedScore");
                double wb = (Double) b.get("weightedScore");
                int c = asc ? Double.compare(wa, wb) : Double.compare(wb, wa);
                if (c != 0) return c;
                int vc = Integer.compare(vb, va);
                if (vc != 0) return vc;
            } else {
                // 未评分项：搜索时站内优先，否则按评论数/新入库排序
                int cc = Integer.compare((Integer) b.get("commentCount"), (Integer) a.get("commentCount"));
                if (cc != 0) return cc;
                int la = "local".equals(a.get("source")) ? 0 : 1;
                int lb = "local".equals(b.get("source")) ? 0 : 1;
                if (la != lb) return Integer.compare(la, lb);
            }
            return Long.compare((Long) b.get("id"), (Long) a.get("id"));
        };
        combined.sort(cmp);

        Map<String, Object> out = paginate(combined, page, size, globalAvg, externalMeta);
        if (kw.isEmpty() && page == 1 && trackStats.isEmpty() && songStats.isEmpty()) {
            out.put("suggested", loadSuggestedTracks(viewerId, combined, 10));
        }
        return out;
    }

    /** 所有人暂无歌曲评分时：按注册引导选的艺人（不足再补流派/热门）拉取网易云热单，轮询去重凑 10 首并自动入库 */
    private List<Map<String, Object>> loadSuggestedTracks(
            Long viewerId, List<Map<String, Object>> existingSongs, int limit) {
        Map<Long, Long> artistNeteaseMap = new HashMap<>();
        jdbcTemplate.query(
                "SELECT id, netease_id FROM artist WHERE netease_id IS NOT NULL AND netease_id > 0",
                rs -> {
                    artistNeteaseMap.put(rs.getLong("id"), rs.getLong("netease_id"));
                });

        List<Long> artistIds = pickSuggestedArtistIds(viewerId, artistNeteaseMap.keySet(), limit);
        List<Long> neteaseIds = new ArrayList<>(artistIds.size());
        for (Long aid : artistIds) {
            Long nid = artistNeteaseMap.get(aid);
            if (nid != null && nid > 0) neteaseIds.add(nid);
        }

        Map<Long, List<ExternalMusicSearchService.ExternalTrack>> byArtist =
                externalSearchService.fetchNeteaseArtistHotSongsBatch(neteaseIds, 4);

        // 轮询每位艺人：先各取第 1 首热单，再取第 2 首……保证歌单分散覆盖用户喜欢的歌手
        List<ExternalMusicSearchService.ExternalTrack> picked = new ArrayList<>(limit);
        java.util.LinkedHashSet<String> seenExtIds = new java.util.LinkedHashSet<>();
        for (int round = 0; round < 4 && picked.size() < limit; round++) {
            for (Long nid : neteaseIds) {
                List<ExternalMusicSearchService.ExternalTrack> list = byArtist.get(nid);
                if (list == null || round >= list.size()) continue;
                ExternalMusicSearchService.ExternalTrack t = list.get(round);
                if (seenExtIds.add(t.externalId())) {
                    picked.add(t);
                    if (picked.size() >= limit) break;
                }
            }
        }

        List<Map<String, Object>> result = new ArrayList<>(limit);
        if (!picked.isEmpty()) {
            upsertExternalTracks(picked, viewerId);
            List<String> extIds = new ArrayList<>(seenExtIds);
            String placeholders = String.join(",", Collections.nCopies(extIds.size(), "?"));
            Map<String, Map<String, Object>> dbByExtId = new HashMap<>();
            jdbcTemplate.query(
                    "SELECT id, external_id, source, title, artist_name, album_name, cover_url, duration_sec, external_url " +
                            "FROM rated_song WHERE source = 'netease' AND external_id IN (" + placeholders + ")",
                    rs -> {
                        String extId = rs.getString("external_id");
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("targetType", "song");
                        m.put("source", rs.getString("source"));
                        m.put("id", rs.getLong("id"));
                        m.put("title", rs.getString("title"));
                        m.put("artistName", rs.getString("artist_name"));
                        m.put("albumName", rs.getString("album_name"));
                        m.put("cover", rs.getString("cover_url"));
                        m.put("durationSec", rs.getInt("duration_sec"));
                        m.put("externalUrl", rs.getString("external_url"));
                        m.put("voteCount", 0);
                        m.put("avgScore", null);
                        m.put("weightedScore", null);
                        m.put("commentCount", 0);
                        m.put("myScore", null);
                        dbByExtId.put(extId, m);
                    },
                    extIds.toArray());

            Map<Long, Integer> songComments = loadCommentCounts("song");
            for (ExternalMusicSearchService.ExternalTrack t : picked) {
                Map<String, Object> row = dbByExtId.get(t.externalId());
                if (row != null) {
                    row.put("commentCount", songComments.getOrDefault((Long) row.get("id"), 0));
                    result.add(row);
                }
            }
        }

        // 外网不可用或不足 10 首时，用站内/库内已有歌曲兜底
        if (result.size() < limit && existingSongs != null) {
            java.util.Set<String> existingKeys = new java.util.HashSet<>();
            for (Map<String, Object> r : result) {
                existingKeys.add(r.get("targetType") + ":" + r.get("id"));
            }
            for (Map<String, Object> r : existingSongs) {
                String k = r.get("targetType") + ":" + r.get("id");
                if (existingKeys.add(k)) {
                    result.add(r);
                    if (result.size() >= limit) break;
                }
            }
        }
        return result;
    }

    /** 当前用户最近评价过的歌手与歌曲（分开返回给评分右栏） */
    public Map<String, Object> myRatings(Long userId, int limit) {
        requireUser(userId);
        int safeLimit = Math.min(30, Math.max(1, limit));

        List<Map<String, Object>> artists = jdbcTemplate.query(
                "SELECT a.id, a.name, a.avatar, v.score " +
                        "FROM rating_vote v JOIN artist a ON a.id = v.target_id " +
                        "WHERE v.target_type = 'artist' AND v.user_id = ? " +
                        "ORDER BY v.updated_at DESC, a.id DESC LIMIT ?",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("targetType", "artist");
                    m.put("id", rs.getLong("id"));
                    m.put("name", rs.getString("name"));
                    m.put("avatar", rs.getString("avatar"));
                    m.put("myScore", rs.getInt("score"));
                    return m;
                },
                userId, safeLimit);

        List<Map<String, Object>> rawTracks = new ArrayList<>();
        rawTracks.addAll(jdbcTemplate.query(
                "SELECT t.id, t.title, u.nickname AS artist_name, t.cover, v.score, v.updated_at " +
                        "FROM rating_vote v " +
                        "JOIN track t ON t.id = v.target_id " +
                        "JOIN app_user u ON u.id = t.artist_id " +
                        "WHERE v.target_type = 'track' AND v.user_id = ? " +
                        "ORDER BY v.updated_at DESC, t.id DESC LIMIT ?",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("targetType", "track");
                    m.put("id", rs.getLong("id"));
                    m.put("title", rs.getString("title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("cover", rs.getString("cover"));
                    m.put("myScore", rs.getInt("score"));
                    Timestamp ts = rs.getTimestamp("updated_at");
                    m.put("_ts", ts == null ? 0L : ts.getTime());
                    return m;
                },
                userId, safeLimit));
        rawTracks.addAll(jdbcTemplate.query(
                "SELECT s.id, s.title, s.artist_name, s.cover_url, v.score, v.updated_at " +
                        "FROM rating_vote v " +
                        "JOIN rated_song s ON s.id = v.target_id " +
                        "WHERE v.target_type = 'song' AND v.user_id = ? " +
                        "ORDER BY v.updated_at DESC, s.id DESC LIMIT ?",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("targetType", "song");
                    m.put("id", rs.getLong("id"));
                    m.put("title", rs.getString("title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("cover", rs.getString("cover_url"));
                    m.put("myScore", rs.getInt("score"));
                    Timestamp ts = rs.getTimestamp("updated_at");
                    m.put("_ts", ts == null ? 0L : ts.getTime());
                    return m;
                },
                userId, safeLimit));

        rawTracks.sort((a, b) -> {
            int c = Long.compare((Long) b.get("_ts"), (Long) a.get("_ts"));
            return c != 0 ? c : Long.compare((Long) b.get("id"), (Long) a.get("id"));
        });
        List<Map<String, Object>> tracks = new ArrayList<>();
        for (int i = 0; i < Math.min(safeLimit, rawTracks.size()); i++) {
            Map<String, Object> row = rawTracks.get(i);
            row.remove("_ts");
            tracks.add(row);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("artists", artists);
        out.put("tracks", tracks);
        return out;
    }

    // ---- 详情 & 打分 ----

    public Map<String, Object> detail(String rawType, Long id, Long viewerId) {
        String type = normalizeType(rawType);
        Map<String, Object> summary = buildSummary(type, id, viewerId);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("targetType", type);
        out.put("targetId", id);
        out.put("rating", summary);

        switch (type) {
            case "artist" -> {
                Map<String, Object> artist = loadArtistMeta(id);
                if (artist == null) throw BusinessException.notFound("歌手");
                out.put("artist", artist);
            }
            case "song" -> {
                Map<String, Object> song = loadSongMeta(id);
                if (song == null) throw BusinessException.notFound("歌曲");
                out.put("song", song);
            }
            case "track" -> {
                Map<String, Object> track = loadTrackMeta(id);
                if (track == null) throw BusinessException.notFound("作品");
                out.put("track", track);
            }
        }
        return out;
    }

    @Transactional
    public Map<String, Object> vote(String rawType, Long id, Integer score, Long userId) {
        requireUser(userId);
        String type = normalizeType(rawType);
        if (score == null || score < -10 || score > 10) {
            throw new BusinessException(400, "评分需为 -10 到 10 的整数");
        }
        ensureTargetExists(type, id);

        int updated = jdbcTemplate.update(
                "UPDATE rating_vote SET score = ?, updated_at = CURRENT_TIMESTAMP " +
                        "WHERE target_type = ? AND target_id = ? AND user_id = ?",
                score, type, id, userId);
        if (updated == 0) {
            try {
                jdbcTemplate.update(
                        "INSERT INTO rating_vote (target_type, target_id, user_id, score, created_at, updated_at) " +
                                "VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)",
                        type, id, userId, score);
            } catch (DuplicateKeyException e) {
                jdbcTemplate.update(
                        "UPDATE rating_vote SET score = ?, updated_at = CURRENT_TIMESTAMP " +
                                "WHERE target_type = ? AND target_id = ? AND user_id = ?",
                        score, type, id, userId);
            }
        }
        return buildSummary(type, id, userId);
    }

    @Transactional
    public Map<String, Object> removeVote(String rawType, Long id, Long userId) {
        requireUser(userId);
        String type = normalizeType(rawType);
        ensureTargetExists(type, id);
        jdbcTemplate.update(
                "DELETE FROM rating_vote WHERE target_type = ? AND target_id = ? AND user_id = ?",
                type, id, userId);
        return buildSummary(type, id, userId);
    }

    // ---- 评论（歌手 / 站外歌曲共用；站内作品沿用 track_comment） ----

    public List<Map<String, Object>> listComments(String rawType, Long targetId, String sort, Long viewerId) {
        String type = normalizeCommentType(rawType);
        ensureTargetExists(type, targetId);
        String order = "latest".equalsIgnoreCase(sort)
                ? "c.id DESC"
                : "c.likes_count DESC, c.id DESC";
        String sql = "SELECT c.id, c.parent_id, c.body, c.likes_count, c.created_at, " +
                "u.id AS uid, u.nickname, u.handle, u.avatar_hue, u.avatar, u.verified " +
                "FROM rating_comment c JOIN app_user u ON u.id = c.user_id " +
                "WHERE c.target_type = ? AND c.target_id = ? " +
                "ORDER BY " + order + " LIMIT 200";
        List<Map<String, Object>> rows = jdbcTemplate.query(sql, (rs, n) -> {
            Map<String, Object> user = new LinkedHashMap<>();
            user.put("id", rs.getLong("uid"));
            user.put("name", rs.getString("nickname"));
            user.put("handle", rs.getString("handle"));
            user.put("hue", rs.getInt("avatar_hue"));
            user.put("avatar", rs.getString("avatar"));
            user.put("verified", rs.getInt("verified") != 0);

            Map<String, Object> m = new LinkedHashMap<>();
            long pid = rs.getLong("parent_id");
            boolean pidNull = rs.wasNull();
            m.put("id", rs.getLong("id"));
            m.put("parentId", pidNull ? null : pid);
            m.put("body", rs.getString("body"));
            m.put("likes", rs.getInt("likes_count"));
            Timestamp ts = rs.getTimestamp("created_at");
            m.put("createdAt", ts == null ? null : String.valueOf(ts));
            m.put("user", user);
            m.put("liked", false);
            return m;
        }, type, targetId);

        if (viewerId != null && !rows.isEmpty()) {
            List<Long> commentIds = rows.stream().map(r -> (Long) r.get("id")).toList();
            String ph = String.join(",", Collections.nCopies(commentIds.size(), "?"));
            List<Object> params = new ArrayList<>(commentIds.size() + 1);
            params.add(viewerId);
            params.addAll(commentIds);
            List<Long> likedIds = jdbcTemplate.query(
                    "SELECT comment_id FROM rating_comment_reaction WHERE user_id = ? AND comment_id IN (" + ph + ")",
                    (rs, n) -> rs.getLong(1),
                    params.toArray());
            Set<Long> likedSet = Set.copyOf(likedIds);
            for (Map<String, Object> r : rows) {
                r.put("liked", likedSet.contains((Long) r.get("id")));
            }
        }
        return rows;
    }

    @Transactional
    public Map<String, Object> addComment(String rawType, Long targetId, String rawBody, Long parentId, Long userId) {
        requireUser(userId);
        String type = normalizeCommentType(rawType);
        ensureTargetExists(type, targetId);
        String body = rawBody == null ? "" : rawBody.trim();
        if (body.isEmpty()) throw new BusinessException(400, "评论内容不能为空");
        if (body.length() > 500) throw new BusinessException(400, "评论最多 500 字");

        if (parentId != null) {
            Integer cnt = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM rating_comment WHERE id = ? AND target_type = ? AND target_id = ?",
                    Integer.class, parentId, type, targetId);
            if (cnt == null || cnt == 0) throw new BusinessException(400, "引用的父评论不存在");
        }

        KeyHolder kh = new GeneratedKeyHolder();
        jdbcTemplate.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO rating_comment (target_type, target_id, user_id, parent_id, body, likes_count, created_at) " +
                            "VALUES (?, ?, ?, ?, ?, 0, CURRENT_TIMESTAMP)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, type);
            ps.setLong(2, targetId);
            ps.setLong(3, userId);
            if (parentId == null) ps.setObject(4, null);
            else ps.setLong(4, parentId);
            ps.setString(5, body);
            return ps;
        }, kh);
        Number key = kh.getKey();
        if (key == null) return Map.of();
        long cid = key.longValue();
        List<Map<String, Object>> one = jdbcTemplate.query(
                "SELECT c.id, c.parent_id, c.body, c.likes_count, c.created_at, " +
                        "u.id AS uid, u.nickname, u.handle, u.avatar_hue, u.avatar, u.verified " +
                        "FROM rating_comment c JOIN app_user u ON u.id = c.user_id WHERE c.id = ?",
                (rs, n) -> {
                    Map<String, Object> user = new LinkedHashMap<>();
                    user.put("id", rs.getLong("uid"));
                    user.put("name", rs.getString("nickname"));
                    user.put("handle", rs.getString("handle"));
                    user.put("hue", rs.getInt("avatar_hue"));
                    user.put("avatar", rs.getString("avatar"));
                    user.put("verified", rs.getInt("verified") != 0);
                    Map<String, Object> m = new LinkedHashMap<>();
                    long pid = rs.getLong("parent_id");
                    boolean pidNull = rs.wasNull();
                    m.put("id", rs.getLong("id"));
                    m.put("parentId", pidNull ? null : pid);
                    m.put("body", rs.getString("body"));
                    m.put("likes", rs.getInt("likes_count"));
                    Timestamp ts = rs.getTimestamp("created_at");
                    m.put("createdAt", ts == null ? null : String.valueOf(ts));
                    m.put("user", user);
                    m.put("liked", false);
                    return m;
                }, cid);
        return one.isEmpty() ? Map.of() : one.get(0);
    }

    @Transactional
    public Map<String, Object> toggleCommentLike(Long commentId, Long userId) {
        requireUser(userId);
        Integer exists = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rating_comment WHERE id = ?", Integer.class, commentId);
        if (exists == null || exists == 0) throw BusinessException.notFound("评论");

        int deleted = jdbcTemplate.update(
                "DELETE FROM rating_comment_reaction WHERE user_id = ? AND comment_id = ?",
                userId, commentId);
        boolean nowLiked;
        if (deleted > 0) {
            jdbcTemplate.update(
                    "UPDATE rating_comment SET likes_count = CASE WHEN likes_count > 0 THEN likes_count - 1 ELSE 0 END WHERE id = ?",
                    commentId);
            nowLiked = false;
        } else {
            try {
                jdbcTemplate.update(
                        "INSERT INTO rating_comment_reaction (user_id, comment_id, created_at) VALUES (?, ?, CURRENT_TIMESTAMP)",
                        userId, commentId);
                jdbcTemplate.update(
                        "UPDATE rating_comment SET likes_count = likes_count + 1 WHERE id = ?",
                        commentId);
            } catch (DuplicateKeyException ignored) {
                // 并发重复点击点赞时保持幂等
            }
            nowLiked = true;
        }
        Integer total = jdbcTemplate.queryForObject(
                "SELECT likes_count FROM rating_comment WHERE id = ?", Integer.class, commentId);
        return Map.of("liked", nowLiked, "likes", total == null ? 0 : total);
    }

    @Transactional
    public void deleteComment(Long commentId, Long userId) {
        requireUser(userId);
        List<Long> owners = jdbcTemplate.query(
                "SELECT user_id FROM rating_comment WHERE id = ?",
                (rs, n) -> rs.getLong(1),
                commentId);
        if (owners.isEmpty()) throw BusinessException.notFound("评论");
        if (!userId.equals(owners.get(0))) throw new BusinessException(403, "只能删除自己的评论");

        List<Long> childIds = jdbcTemplate.query(
                "SELECT id FROM rating_comment WHERE parent_id = ?",
                (rs, n) -> rs.getLong(1),
                commentId);
        if (!childIds.isEmpty()) {
            String ph = String.join(",", Collections.nCopies(childIds.size(), "?"));
            jdbcTemplate.update("DELETE FROM rating_comment_reaction WHERE comment_id IN (" + ph + ")", childIds.toArray());
        }
        jdbcTemplate.update("DELETE FROM rating_comment WHERE parent_id = ?", commentId);
        jdbcTemplate.update("DELETE FROM rating_comment_reaction WHERE comment_id = ?", commentId);
        jdbcTemplate.update("DELETE FROM rating_comment WHERE id = ?", commentId);
    }

    // ---- 内部辅助 ----

    private int upsertExternalTracks(List<ExternalMusicSearchService.ExternalTrack> tracks, Long viewerId) {
        int inserted = 0;
        for (ExternalMusicSearchService.ExternalTrack t : tracks) {
            List<Map<String, Object>> existing = jdbcTemplate.query(
                    "SELECT id, cover_url, preview_url, external_url FROM rated_song WHERE source = ? AND external_id = ?",
                    (rs, n) -> {
                        Map<String, Object> m = new HashMap<>();
                        m.put("id", rs.getLong("id"));
                        m.put("cover_url", rs.getString("cover_url"));
                        m.put("preview_url", rs.getString("preview_url"));
                        m.put("external_url", rs.getString("external_url"));
                        return m;
                    },
                    t.source(), t.externalId());
            if (!existing.isEmpty()) {
                Map<String, Object> cur = existing.get(0);
                boolean needCover = isBlank(cur.get("cover_url")) && t.coverUrl() != null;
                boolean needPrev = isBlank(cur.get("preview_url")) && t.previewUrl() != null;
                boolean needUrl = isBlank(cur.get("external_url")) && t.externalUrl() != null;
                if (needCover || needPrev || needUrl) {
                    jdbcTemplate.update(
                            "UPDATE rated_song SET cover_url = ?, preview_url = ?, external_url = ? WHERE id = ?",
                            needCover ? t.coverUrl() : cur.get("cover_url"),
                            needPrev ? t.previewUrl() : cur.get("preview_url"),
                            needUrl ? t.externalUrl() : cur.get("external_url"),
                            cur.get("id"));
                }
                continue;
            }
            try {
                jdbcTemplate.update(
                        "INSERT INTO rated_song (source, external_id, title, artist_name, album_name, cover_url, duration_sec, external_url, preview_url, created_by, created_at) " +
                                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, CURRENT_TIMESTAMP)",
                        t.source(), t.externalId(), t.title(), t.artistName(), t.albumName(),
                        t.coverUrl(), t.durationSec(), t.externalUrl(), t.previewUrl(), viewerId);
                inserted++;
            } catch (DuplicateKeyException ignored) {
                // 并发搜索重复入库安全忽略
            }
        }
        return inserted;
    }

    private Map<String, Object> buildSummary(String type, Long id, Long viewerId) {
        Map<Long, VoteStat> stats;
        double globalAvg;
        int commentCount;
        if ("artist".equals(type)) {
            stats = loadVoteStats("artist");
            globalAvg = calcGlobalAvg(stats);
            commentCount = countSingleTargetComments("artist", id);
        } else {
            Map<Long, VoteStat> ts = loadVoteStats("track");
            Map<Long, VoteStat> ss = loadVoteStats("song");
            globalAvg = calcCombinedGlobalAvg(ts, ss);
            stats = "track".equals(type) ? ts : ss;
            commentCount = "track".equals(type)
                    ? countTrackComments(id)
                    : countSingleTargetComments("song", id);
        }
        VoteStat st = stats.get(id);
        int vc = st == null ? 0 : st.count();
        Double avg = vc == 0 ? null : round1(st.sum() / vc);
        Double weighted = vc == 0 ? null : round1(weightedScore(st.sum() / vc, vc, globalAvg));
        Integer myScore = null;
        if (viewerId != null) {
            List<Integer> mine = jdbcTemplate.query(
                    "SELECT score FROM rating_vote WHERE target_type = ? AND target_id = ? AND user_id = ?",
                    (rs, n) -> rs.getInt(1),
                    type, id, viewerId);
            if (!mine.isEmpty()) myScore = mine.get(0);
        }

        // 5 档分布直接在 SQL 聚合，避免把全部原始评分拉进内存
        int[] buckets = new int[5];
        if (vc > 0) {
            jdbcTemplate.query(
                    "SELECT " +
                            "COALESCE(SUM(CASE WHEN score <= -7 THEN 1 ELSE 0 END), 0), " +
                            "COALESCE(SUM(CASE WHEN score BETWEEN -6 AND -3 THEN 1 ELSE 0 END), 0), " +
                            "COALESCE(SUM(CASE WHEN score BETWEEN -2 AND 2 THEN 1 ELSE 0 END), 0), " +
                            "COALESCE(SUM(CASE WHEN score BETWEEN 3 AND 6 THEN 1 ELSE 0 END), 0), " +
                            "COALESCE(SUM(CASE WHEN score >= 7 THEN 1 ELSE 0 END), 0) " +
                            "FROM rating_vote WHERE target_type = ? AND target_id = ?",
                    rs -> {
                        for (int i = 0; i < 5; i++) buckets[i] = rs.getInt(i + 1);
                    },
                    type, id);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("weightedScore", weighted);
        out.put("avgScore", avg);
        out.put("voteCount", vc);
        out.put("commentCount", commentCount);
        out.put("globalAvg", round1(globalAvg));
        out.put("smoothing", BAYES_M);
        out.put("myScore", myScore);
        out.put("distribution", List.of(
                Map.of("label", "-10~-7", "count", buckets[0]),
                Map.of("label", "-6~-3", "count", buckets[1]),
                Map.of("label", "-2~2", "count", buckets[2]),
                Map.of("label", "3~6", "count", buckets[3]),
                Map.of("label", "7~10", "count", buckets[4])
        ));
        return out;
    }

    private Map<Long, VoteStat> loadVoteStats(String type) {
        Map<Long, VoteStat> map = new HashMap<>();
        jdbcTemplate.query(
                "SELECT target_id, COUNT(*) AS cnt, COALESCE(SUM(score), 0) AS total FROM rating_vote WHERE target_type = ? GROUP BY target_id",
                rs -> {
                    map.put(rs.getLong("target_id"), new VoteStat(rs.getInt("cnt"), rs.getDouble("total")));
                },
                type);
        return map;
    }

    private Map<Long, Integer> loadCommentCounts(String type) {
        Map<Long, Integer> map = new HashMap<>();
        jdbcTemplate.query(
                "SELECT target_id, COUNT(*) AS cnt FROM rating_comment WHERE target_type = ? GROUP BY target_id",
                rs -> {
                    map.put(rs.getLong("target_id"), rs.getInt("cnt"));
                },
                type);
        return map;
    }

    private Map<Long, Integer> loadMyScores(String type, Long viewerId) {
        Map<Long, Integer> map = new HashMap<>();
        if (viewerId == null) return map;
        jdbcTemplate.query(
                "SELECT target_id, score FROM rating_vote WHERE target_type = ? AND user_id = ?",
                rs -> {
                    map.put(rs.getLong("target_id"), rs.getInt("score"));
                },
                type, viewerId);
        return map;
    }

    private int countSingleTargetComments(String type, Long id) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM rating_comment WHERE target_type = ? AND target_id = ?",
                Integer.class, type, id);
        return cnt == null ? 0 : cnt;
    }

    private int countTrackComments(Long id) {
        Integer cnt = jdbcTemplate.queryForObject(
                "SELECT COALESCE(comments_count, 0) FROM track WHERE id = ?", Integer.class, id);
        return cnt == null ? 0 : cnt;
    }

    private Map<String, Object> loadArtistMeta(Long id) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
                "SELECT id, netease_id, name, alias, avatar, bio, music_size, album_size FROM artist WHERE id = ?",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("_neId", rs.getLong("netease_id"));
                    m.put("name", rs.getString("name"));
                    m.put("alias", rs.getString("alias"));
                    m.put("avatar", rs.getString("avatar"));
                    m.put("bio", rs.getString("bio"));
                    m.put("musicSize", rs.getInt("music_size"));
                    m.put("albumSize", rs.getInt("album_size"));
                    return m;
                },
                id);
        if (rows.isEmpty()) return null;
        Map<String, Object> artist = rows.get(0);
        Long neId = (Long) artist.remove("_neId");
        // 本地暂无简介时懒加载一次网易云 briefDesc 并写回库
        if (isBlank(artist.get("bio")) && neId != null && neId > 0) {
            String fetched = externalSearchService.fetchNeteaseArtistBio(neId);
            if (!isBlank(fetched)) {
                artist.put("bio", fetched);
                try {
                    jdbcTemplate.update("UPDATE artist SET bio = ? WHERE id = ?", fetched, id);
                } catch (Exception ignored) {}
            }
        }
        List<String> cats = jdbcTemplate.query(
                "SELECT category FROM artist_genre WHERE artist_id = ? ORDER BY sort_order",
                (rs, n) -> rs.getString(1),
                id);
        artist.put("categories", cats);
        return artist;
    }

    private Map<String, Object> loadSongMeta(Long id) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
                "SELECT id, source, external_id, title, artist_name, album_name, cover_url, duration_sec, external_url, preview_url FROM rated_song WHERE id = ?",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("source", rs.getString("source"));
                    m.put("externalId", rs.getString("external_id"));
                    m.put("title", rs.getString("title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("albumName", rs.getString("album_name"));
                    m.put("coverUrl", rs.getString("cover_url"));
                    m.put("durationSec", rs.getInt("duration_sec"));
                    m.put("externalUrl", rs.getString("external_url"));
                    m.put("previewUrl", rs.getString("preview_url"));
                    return m;
                },
                id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private Map<String, Object> loadTrackMeta(Long id) {
        List<Map<String, Object>> rows = jdbcTemplate.query(
                "SELECT t.id, t.title, u.nickname AS artist_name, t.cover FROM track t JOIN app_user u ON u.id = t.artist_id WHERE t.id = ?",
                (rs, n) -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong("id"));
                    m.put("title", rs.getString("title"));
                    m.put("artistName", rs.getString("artist_name"));
                    m.put("cover", rs.getString("cover"));
                    return m;
                },
                id);
        return rows.isEmpty() ? null : rows.get(0);
    }

    private void ensureTargetExists(String type, Long id) {
        if (id == null) throw BusinessException.notFound("评分对象");
        String table = switch (type) {
            case "artist" -> "artist";
            case "track" -> "track";
            case "song" -> "rated_song";
            default -> throw new BusinessException(400, "不支持的评分类型");
        };
        Integer cnt = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE id = ?", Integer.class, id);
        if (cnt == null || cnt == 0) throw BusinessException.notFound("评分对象");
    }

    private static void applyStats(Map<String, Object> r, VoteStat st, double globalAvg, Integer myScore) {
        int vc = st == null ? 0 : st.count();
        r.put("voteCount", vc);
        r.put("avgScore", vc == 0 ? null : round1(st.sum() / vc));
        r.put("weightedScore", vc == 0 ? null : round1(weightedScore(st.sum() / vc, vc, globalAvg)));
        r.put("myScore", myScore);
    }

    private static boolean matchesQuery(Map<String, Object> r, String kw) {
        if (kw.isEmpty()) return true;
        String haystack = (
                String.valueOf(r.getOrDefault("title", "")) + " " +
                String.valueOf(r.getOrDefault("artistName", "")) + " " +
                (r.get("albumName") == null ? "" : String.valueOf(r.get("albumName")))
        ).toLowerCase(Locale.ROOT);
        for (String token : kw.split("\\s+")) {
            if (!token.isEmpty() && !haystack.contains(token)) return false;
        }
        return true;
    }

    private static double calcGlobalAvg(Map<Long, VoteStat> stats) {
        int count = 0;
        double sum = 0;
        for (VoteStat st : stats.values()) {
            count += st.count();
            sum += st.sum();
        }
        return count < PRIOR_MIN_VOTES ? 0.0 : sum / count;
    }

    private static double calcCombinedGlobalAvg(Map<Long, VoteStat> a, Map<Long, VoteStat> b) {
        int count = 0;
        double sum = 0;
        for (VoteStat st : a.values()) {
            count += st.count();
            sum += st.sum();
        }
        for (VoteStat st : b.values()) {
            count += st.count();
            sum += st.sum();
        }
        return count < PRIOR_MIN_VOTES ? 0.0 : sum / count;
    }

    private static double weightedScore(double avg, int votes, double globalAvg) {
        return (votes / (votes + BAYES_M)) * avg + (BAYES_M / (votes + BAYES_M)) * globalAvg;
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }

    private static Map<String, Object> paginate(
            List<Map<String, Object>> all,
            int page,
            int size,
            double globalAvg,
            Map<String, Object> externalMeta
    ) {
        int safePage = Math.max(1, page);
        int safeSize = Math.min(100, Math.max(1, size));
        int from = Math.min(all.size(), (safePage - 1) * safeSize);
        int to = Math.min(all.size(), from + safeSize);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("list", all.subList(from, to));
        out.put("total", all.size());
        out.put("page", safePage);
        out.put("size", safeSize);
        out.put("hasMore", to < all.size());
        out.put("globalAvg", round1(globalAvg));
        out.put("smoothing", BAYES_M);
        if (externalMeta != null) out.put("external", externalMeta);
        return out;
    }

    private static boolean isBlank(Object v) {
        return v == null || String.valueOf(v).isBlank();
    }

    private static void requireUser(Long userId) {
        if (userId == null) throw new BusinessException(401, "请先登录");
    }

    private static String normalizeType(String raw) {
        String t = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (!VALID_TYPES.contains(t)) throw new BusinessException(400, "不支持的评分类型: " + raw);
        return t;
    }

    private static String normalizeCommentType(String raw) {
        String t = raw == null ? "" : raw.trim().toLowerCase(Locale.ROOT);
        if (!COMMENT_TYPES.contains(t)) throw new BusinessException(400, "不支持的评论对象: " + raw);
        return t;
    }
}
