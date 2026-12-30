package com.undercurrent.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.undercurrent.common.BoundedTtlCache;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 站外歌曲检索客户端（网易云公开接口 + Spotify Client Credentials）。
 * 搜索结果带短期内存缓存，并由 RatingService 自动去重入库到 rated_song。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExternalMusicSearchService {

    public record ExternalTrack(
            String source,
            String externalId,
            String title,
            String artistName,
            String albumName,
            String coverUrl,
            int durationSec,
            String externalUrl,
            String previewUrl
    ) {}

    public record ExternalArtist(
            long neteaseId,
            String name,
            String alias,
            String avatar,
            int musicSize,
            int albumSize
    ) {}

    public record SearchBundle(
            List<ExternalTrack> tracks,
            String neteaseStatus,
            String spotifyStatus
    ) {}

    public record ArtistSearchBundle(
            List<ExternalArtist> artists,
            String neteaseStatus
    ) {}

    private static final long CACHE_TTL_MS = 5 * 60_000L;
    private static final long HOT_SONGS_POS_TTL_MS = 30 * 60_000L;
    private static final long HOT_SONGS_NEG_TTL_MS = 5 * 60_000L;
    private static final long BIO_POS_TTL_MS = 24 * 60 * 60_000L;
    private static final long BIO_NEG_TTL_MS = 6 * 60 * 60_000L;
    private static final String EMPTY_SENTINEL = "";
    private static final int PER_SOURCE_LIMIT = 10;
    private static final int TRACK_SEARCH_LIMIT = 30;

    private final ObjectMapper objectMapper;

    @Value("${app.spotify.client-id:}")
    private String spotifyClientId;

    @Value("${app.spotify.client-secret:}")
    private String spotifyClientSecret;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** 独立有界线程池，避免外部 HTTP 阻塞 ForkJoinPool.commonPool() */
    private final ExecutorService httpExecutor = new ThreadPoolExecutor(
            2, 8, 60L, TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(64),
            r -> {
                Thread t = new Thread(r, "external-music-http");
                t.setDaemon(true);
                return t;
            },
            new ThreadPoolExecutor.CallerRunsPolicy());

    private final BoundedTtlCache<String, SearchBundle> cache = new BoundedTtlCache<>(500);
    private final BoundedTtlCache<String, ArtistSearchBundle> artistCache = new BoundedTtlCache<>(500);
    private final BoundedTtlCache<Long, String> bioCache = new BoundedTtlCache<>(2_000);
    private final BoundedTtlCache<Long, List<ExternalTrack>> hotSongsCache = new BoundedTtlCache<>(500);
    private final ReentrantLock spotifyTokenLock = new ReentrantLock();
    private volatile String spotifyToken;
    private volatile long spotifyTokenExpiresAt;

    @PreDestroy
    public void shutdown() {
        httpExecutor.shutdownNow();
    }

    public SearchBundle searchAll(String rawQuery) {
        String q = rawQuery == null ? "" : rawQuery.trim();
        if (q.length() < 2) {
            return new SearchBundle(List.of(), "skipped", isSpotifyConfigured() ? "skipped" : "unconfigured");
        }
        String key = q.toLowerCase(Locale.ROOT);
        SearchBundle hit = cache.get(key);
        if (hit != null) {
            return hit;
        }

        CompletableFuture<SourceResult> neFuture = CompletableFuture
                .supplyAsync(() -> searchNetease(q), httpExecutor)
                .completeOnTimeout(new SourceResult(List.of(), "error"), 7, TimeUnit.SECONDS);
        CompletableFuture<SourceResult> spFuture = CompletableFuture
                .supplyAsync(() -> searchSpotify(q), httpExecutor)
                .completeOnTimeout(new SourceResult(List.of(), "error"), 7, TimeUnit.SECONDS);

        SourceResult ne = neFuture.join();
        SourceResult sp = spFuture.join();

        List<ExternalTrack> merged = new ArrayList<>(ne.tracks().size() + sp.tracks().size());
        merged.addAll(ne.tracks());
        merged.addAll(sp.tracks());

        SearchBundle bundle = new SearchBundle(merged, ne.status(), sp.status());
        // 仅在至少有一个源成功时缓存，避免瞬时断网锁死结果 5 分钟
        if ("ok".equals(ne.status()) || "ok".equals(sp.status())) {
            cache.put(key, bundle, CACHE_TTL_MS);
        }
        return bundle;
    }

    private record SourceResult(List<ExternalTrack> tracks, String status) {}

    /** 按网易云歌手 id 并发拉取热单（供歌曲榜空评分态推荐，带 30 分钟缓存与超时保护） */
    public Map<Long, List<ExternalTrack>> fetchNeteaseArtistHotSongsBatch(List<Long> neteaseIds, int perArtist) {
        Map<Long, List<ExternalTrack>> out = new LinkedHashMap<>();
        if (neteaseIds == null || neteaseIds.isEmpty()) return out;
        Map<Long, CompletableFuture<List<ExternalTrack>>> futures = new LinkedHashMap<>();
        for (Long nid : neteaseIds) {
            if (nid == null || nid <= 0 || futures.containsKey(nid)) continue;
            futures.put(nid, CompletableFuture
                    .supplyAsync(() -> fetchNeteaseArtistHotSongs(nid, perArtist), httpExecutor)
                    .completeOnTimeout(List.of(), 6, TimeUnit.SECONDS));
        }
        for (Map.Entry<Long, CompletableFuture<List<ExternalTrack>>> e : futures.entrySet()) {
            out.put(e.getKey(), e.getValue().join());
        }
        return out;
    }

    private List<ExternalTrack> fetchNeteaseArtistHotSongs(long neteaseId, int perArtist) {
        List<ExternalTrack> cached = hotSongsCache.get(neteaseId);
        if (cached != null) {
            return cached.size() <= perArtist ? cached : cached.subList(0, perArtist);
        }
        try {
            String url = "https://music.163.com/api/artist/" + neteaseId;
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36")
                    .header("Referer", "https://music.163.com/")
                    .header("Cookie", "appver=2.0.2; os=pc")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) {
                log.warn("网易云歌手热单 HTTP {}（id={}）", resp.statusCode(), neteaseId);
                hotSongsCache.put(neteaseId, List.of(), HOT_SONGS_NEG_TTL_MS);
                return List.of();
            }
            JsonNode songs = objectMapper.readTree(resp.body()).path("hotSongs");
            if (!songs.isArray() || songs.isEmpty()) {
                hotSongsCache.put(neteaseId, List.of(), HOT_SONGS_NEG_TTL_MS);
                return List.of();
            }
            List<ExternalTrack> parsed = new ArrayList<>();
            int maxStore = Math.max(perArtist, 10);
            for (JsonNode s : songs) {
                if (parsed.size() >= maxStore) break;
                String extId = s.path("id").asText("").trim();
                String title = s.path("name").asText("").trim();
                if (extId.isEmpty() || title.isEmpty()) continue;

                List<String> artists = new ArrayList<>();
                for (JsonNode ar : s.path("artists")) {
                    String name = ar.path("name").asText("").trim();
                    if (!name.isEmpty()) artists.add(name);
                }
                String artistName = artists.isEmpty() ? "未知歌手" : String.join(" / ", artists);
                JsonNode album = s.path("album");
                String albumName = blankToNull(album.path("name").asText(null));
                String pic = blankToNull(album.path("picUrl").asText(null));
                if (pic != null) {
                    if (pic.startsWith("http://")) pic = "https://" + pic.substring(7);
                    pic = pic + (pic.contains("?") ? "&param=240y240" : "?param=240y240");
                }
                int durationSec = Math.max(0, s.path("duration").asInt(0) / 1000);
                parsed.add(new ExternalTrack(
                        "netease",
                        extId,
                        truncate(title, 200),
                        truncate(artistName, 200),
                        truncate(albumName, 200),
                        truncate(pic, 500),
                        durationSec,
                        "https://music.163.com/#/song?id=" + extId,
                        null
                ));
            }
            hotSongsCache.put(neteaseId, parsed, parsed.isEmpty() ? HOT_SONGS_NEG_TTL_MS : HOT_SONGS_POS_TTL_MS);
            return parsed.size() <= perArtist ? parsed : parsed.subList(0, perArtist);
        } catch (Exception e) {
            log.warn("网易云歌手热单拉取失败（id={}）：{}", neteaseId, e.getMessage());
            hotSongsCache.put(neteaseId, List.of(), HOT_SONGS_NEG_TTL_MS);
            return List.of();
        }
    }

    /** 按网易云歌手 id 拉取艺人简介（带正/负缓存，避免无简介艺人每次详情都打外网） */
    public String fetchNeteaseArtistBio(long neteaseId) {
        if (neteaseId <= 0) return null;
        String cached = bioCache.get(neteaseId);
        if (cached != null) {
            return EMPTY_SENTINEL.equals(cached) ? null : cached;
        }
        try {
            String url = "https://music.163.com/api/v1/artist/" + neteaseId;
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(5))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36")
                    .header("Referer", "https://music.163.com/")
                    .header("Cookie", "appver=2.0.2; os=pc")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) {
                bioCache.put(neteaseId, EMPTY_SENTINEL, 10 * 60_000L);
                return null;
            }
            JsonNode root = objectMapper.readTree(resp.body());
            String bio = blankToNull(root.path("briefDesc").asText(null));
            if (bio == null) bio = blankToNull(root.path("artist").path("briefDesc").asText(null));
            if (bio == null) {
                bioCache.put(neteaseId, EMPTY_SENTINEL, BIO_NEG_TTL_MS);
                return null;
            }
            String clean = truncate(bio.replaceAll("\\s+", " ").trim(), 500);
            bioCache.put(neteaseId, clean, BIO_POS_TTL_MS);
            return clean;
        } catch (Exception e) {
            log.warn("网易云歌手简介拉取失败（id={}）：{}", neteaseId, e.getMessage());
            bioCache.put(neteaseId, EMPTY_SENTINEL, 5 * 60_000L);
            return null;
        }
    }

    /** 检索网易云歌手（type=100），带 5 分钟缓存，由 RatingService 去重自动入库到 artist */
    public ArtistSearchBundle searchNeteaseArtists(String rawQuery) {
        String q = rawQuery == null ? "" : rawQuery.trim();
        if (q.length() < 2) {
            return new ArtistSearchBundle(List.of(), "skipped");
        }
        String key = q.toLowerCase(Locale.ROOT);
        ArtistSearchBundle hit = artistCache.get(key);
        if (hit != null) {
            return hit;
        }
        try {
            String encoded = URLEncoder.encode(q, StandardCharsets.UTF_8);
            String url = "https://music.163.com/api/cloudsearch/pc?s=" + encoded + "&type=100&limit=" + PER_SOURCE_LIMIT;
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36")
                    .header("Referer", "https://music.163.com/")
                    .header("Cookie", "appver=2.0.2; os=pc")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) {
                log.warn("网易云歌手搜索 HTTP {}", resp.statusCode());
                return new ArtistSearchBundle(List.of(), "error");
            }
            JsonNode artists = objectMapper.readTree(resp.body()).path("result").path("artists");
            List<ExternalArtist> out = new ArrayList<>();
            if (artists.isArray()) {
                for (JsonNode a : artists) {
                    long neId = a.path("id").asLong(0);
                    String name = a.path("name").asText("").trim();
                    if (neId <= 0 || name.isEmpty()) continue;

                    // 无真实头像（picId<=0 / 空 picUrl / 网易云默认剪影）直接丢弃，避免垃圾数据入库
                    long picId = a.path("picId").asLong(0);
                    String pic = blankToNull(a.path("picUrl").asText(null));
                    if (picId <= 0 || pic == null || pic.contains("5639395138885805")) {
                        continue;
                    }
                    if (pic.startsWith("http://")) pic = "https://" + pic.substring(7);
                    pic = pic + (pic.contains("?") ? "&param=240y240" : "?param=240y240");

                    List<String> aliases = new ArrayList<>();
                    for (JsonNode al : a.path("alias")) {
                        String v = al.asText("").trim();
                        if (!v.isEmpty() && !aliases.contains(v)) aliases.add(v);
                    }
                    for (JsonNode tr : a.path("transNames")) {
                        String v = tr.asText("").trim();
                        if (!v.isEmpty() && !aliases.contains(v)) aliases.add(v);
                    }
                    String alias = aliases.isEmpty() ? null : truncate(String.join("，", aliases), 200);
                    out.add(new ExternalArtist(
                            neId,
                            truncate(name, 120),
                            alias,
                            truncate(pic, 255),
                            Math.max(0, a.path("musicSize").asInt(0)),
                            Math.max(0, a.path("albumSize").asInt(0))
                    ));
                }
            }
            ArtistSearchBundle bundle = new ArtistSearchBundle(out, "ok");
            artistCache.put(key, bundle, CACHE_TTL_MS);
            return bundle;
        } catch (Exception e) {
            log.warn("网易云歌手搜索失败（q={}）：{}", q, e.getMessage());
            return new ArtistSearchBundle(List.of(), "error");
        }
    }

    private SourceResult searchNetease(String q) {
        try {
            String encoded = URLEncoder.encode(q, StandardCharsets.UTF_8);
            String url = "https://music.163.com/api/cloudsearch/pc?s=" + encoded + "&type=1&limit=" + TRACK_SEARCH_LIMIT;
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(6))
                    .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36")
                    .header("Referer", "https://music.163.com/")
                    .header("Cookie", "appver=2.0.2; os=pc")
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) {
                log.warn("网易云搜索 HTTP {}", resp.statusCode());
                return new SourceResult(List.of(), "error");
            }
            JsonNode songs = objectMapper.readTree(resp.body()).path("result").path("songs");
            if (!songs.isArray()) {
                return new SourceResult(List.of(), "ok");
            }
            List<ExternalTrack> out = new ArrayList<>();
            for (JsonNode s : songs) {
                String extId = s.path("id").asText("").trim();
                String title = s.path("name").asText("").trim();
                if (extId.isEmpty() || title.isEmpty()) continue;

                List<String> artists = new ArrayList<>();
                for (JsonNode ar : s.path("ar")) {
                    String name = ar.path("name").asText("").trim();
                    if (!name.isEmpty()) artists.add(name);
                }
                String artistName = artists.isEmpty() ? "未知歌手" : String.join(" / ", artists);
                String albumName = blankToNull(s.path("al").path("name").asText(null));
                String pic = blankToNull(s.path("al").path("picUrl").asText(null));
                if (pic != null) {
                    if (pic.startsWith("http://")) pic = "https://" + pic.substring(7);
                    pic = pic + (pic.contains("?") ? "&param=240y240" : "?param=240y240");
                }
                int durationSec = Math.max(0, s.path("dt").asInt(0) / 1000);
                out.add(new ExternalTrack(
                        "netease",
                        extId,
                        truncate(title, 200),
                        truncate(artistName, 200),
                        truncate(albumName, 200),
                        truncate(pic, 500),
                        durationSec,
                        "https://music.163.com/#/song?id=" + extId,
                        null
                ));
            }
            return new SourceResult(out, "ok");
        } catch (Exception e) {
            log.warn("网易云搜索失败（q={}）：{}", q, e.getMessage());
            return new SourceResult(List.of(), "error");
        }
    }

    private boolean isSpotifyConfigured() {
        return spotifyClientId != null && !spotifyClientId.isBlank()
                && spotifyClientSecret != null && !spotifyClientSecret.isBlank();
    }

    private SourceResult searchSpotify(String q) {
        if (!isSpotifyConfigured()) {
            return new SourceResult(List.of(), "unconfigured");
        }
        try {
            String token = getSpotifyToken();
            if (token == null) {
                return new SourceResult(List.of(), "error");
            }
            String encoded = URLEncoder.encode(q, StandardCharsets.UTF_8);
            String url = "https://api.spotify.com/v1/search?q=" + encoded + "&type=track&limit=" + TRACK_SEARCH_LIMIT;
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(6))
                    .header("Authorization", "Bearer " + token)
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() == 401) {
                spotifyTokenLock.lock();
                try {
                    if (token.equals(spotifyToken)) {
                        spotifyToken = null;
                        spotifyTokenExpiresAt = 0;
                    }
                } finally {
                    spotifyTokenLock.unlock();
                }
                return new SourceResult(List.of(), "error");
            }
            if (resp.statusCode() != 200) {
                log.warn("Spotify 搜索 HTTP {}", resp.statusCode());
                return new SourceResult(List.of(), "error");
            }
            JsonNode items = objectMapper.readTree(resp.body()).path("tracks").path("items");
            if (!items.isArray()) {
                return new SourceResult(List.of(), "ok");
            }
            List<ExternalTrack> out = new ArrayList<>();
            for (JsonNode s : items) {
                String extId = s.path("id").asText("").trim();
                String title = s.path("name").asText("").trim();
                if (extId.isEmpty() || title.isEmpty()) continue;

                List<String> artists = new ArrayList<>();
                for (JsonNode ar : s.path("artists")) {
                    String name = ar.path("name").asText("").trim();
                    if (!name.isEmpty()) artists.add(name);
                }
                String artistName = artists.isEmpty() ? "Unknown Artist" : String.join(" / ", artists);
                JsonNode album = s.path("album");
                String albumName = blankToNull(album.path("name").asText(null));
                String cover = pickSpotifyCover(album.path("images"));
                int durationSec = Math.max(0, s.path("duration_ms").asInt(0) / 1000);
                String extUrl = blankToNull(s.path("external_urls").path("spotify").asText(null));
                String previewUrl = blankToNull(s.path("preview_url").asText(null));
                out.add(new ExternalTrack(
                        "spotify",
                        extId,
                        truncate(title, 200),
                        truncate(artistName, 200),
                        truncate(albumName, 200),
                        truncate(cover, 500),
                        durationSec,
                        truncate(extUrl, 500),
                        truncate(previewUrl, 500)
                ));
            }
            return new SourceResult(out, "ok");
        } catch (Exception e) {
            log.warn("Spotify 搜索失败（q={}）：{}", q, e.getMessage());
            return new SourceResult(List.of(), "error");
        }
    }

    private String getSpotifyToken() throws Exception {
        long now = System.currentTimeMillis();
        String cached = spotifyToken;
        if (cached != null && spotifyTokenExpiresAt > now + 60_000L) {
            return cached;
        }
        spotifyTokenLock.lock();
        try {
            now = System.currentTimeMillis();
            if (spotifyToken != null && spotifyTokenExpiresAt > now + 60_000L) {
                return spotifyToken;
            }
            String basic = Base64.getEncoder().encodeToString(
                    (spotifyClientId.trim() + ":" + spotifyClientSecret.trim()).getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://accounts.spotify.com/api/token"))
                    .timeout(Duration.ofSeconds(6))
                    .header("Authorization", "Basic " + basic)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString("grant_type=client_credentials"))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) {
                log.warn("Spotify token 获取失败 HTTP {}", resp.statusCode());
                return null;
            }
            JsonNode root = objectMapper.readTree(resp.body());
            String token = blankToNull(root.path("access_token").asText(null));
            long expiresIn = root.path("expires_in").asLong(3600);
            if (token != null) {
                spotifyToken = token;
                spotifyTokenExpiresAt = now + expiresIn * 1000L;
            }
            return token;
        } finally {
            spotifyTokenLock.unlock();
        }
    }

    private static String pickSpotifyCover(JsonNode images) {
        if (!images.isArray() || images.isEmpty()) return null;
        String fallback = null;
        for (JsonNode img : images) {
            String url = blankToNull(img.path("url").asText(null));
            if (url == null) continue;
            if (fallback == null) fallback = url;
            int w = img.path("width").asInt(0);
            if (w >= 200 && w <= 400) return url;
        }
        return fallback;
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    /** 方便对外返回来源状态 */
    public Map<String, Object> externalMeta(SearchBundle bundle, int ingestedCount) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("neteaseStatus", bundle.neteaseStatus());
        m.put("spotifyStatus", bundle.spotifyStatus());
        m.put("ingestedCount", ingestedCount);
        return m;
    }
}
