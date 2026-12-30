package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.domain.PollOption;
import com.undercurrent.domain.Post;
import com.undercurrent.domain.Sticker;
import com.undercurrent.dto.CreatePollRequest;
import com.undercurrent.dto.UploadImageRequest;
import com.undercurrent.dto.VoteRequest;
import com.undercurrent.mapper.ComposerMapper;
import com.undercurrent.mapper.NotificationMapper;
import com.undercurrent.mapper.PostMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 发帖工具栏：图片上传 / 公共表情库 / 投票 */
@Service
@RequiredArgsConstructor
public class ComposerService {

    private final ComposerMapper composerMapper;
    private final PostMapper postMapper;
    private final NotificationMapper notificationMapper;
    private final UserSettingsService settingsService;

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    /** 图片上限 20MB；视频上限 100MB */
    private static final int MAX_IMAGE_BYTES = 20 * 1024 * 1024;
    private static final long MAX_VIDEO_BYTES = 100L * 1024 * 1024;

    /** 图片魔数 → 扩展名。按真实格式落盘原字节，不再重编码（重编码会把 GIF 压成静态图、JPG 转 PNG 体积暴涨） */
    private String sniffImageExt(byte[] b) {
        if (b == null || b.length < 12) return null;
        if ((b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "jpg";                       // JPEG
        if ((b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "png";   // PNG
        if (b[0] == 'G' && b[1] == 'I' && b[2] == 'F') return "gif";                            // GIF
        if (b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";   // WEBP
        return null;
    }

    /** 视频魔数 → 扩展名：ftyp 盒(mp4/mov) 与 EBML 头(webm) */
    private String sniffVideoExt(byte[] b) {
        if (b == null || b.length < 12) return null;
        if (b[4] == 'f' && b[5] == 't' && b[6] == 'y' && b[7] == 'p') {
            // 主要品牌 qt → mov，其余（isom/mp42/msnh 等）→ mp4
            if ((b[8] == 'q' && b[9] == 't') || (b[8] == 'm' && b[9] == 'o' && b[10] == 'o' && b[11] == 'v')) return "mov";
            return "mp4";
        }
        if ((b[0] & 0xFF) == 0x1A && (b[1] & 0xFF) == 0x45 && (b[2] & 0xFF) == 0xDF && (b[3] & 0xFF) == 0xA3) return "webm";
        return null;
    }

    /** 通用图片上传：按真实格式原样落盘 uploads/{kind}s/{uuid}.{ext}，返回相对路径供前端拼 API_BASE */
    public String uploadImage(UploadImageRequest req, String kind) {
        if (req == null || req.getData() == null || req.getData().isBlank()) {
            throw new BusinessException(400, "请选择图片");
        }
        String data = req.getData();
        int comma = data.indexOf(',');
        if (data.startsWith("data:") && comma > 0) {
            data = data.substring(comma + 1);
        }
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(data);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(400, "图片数据格式错误");
        }
        if (bytes.length == 0 || bytes.length > MAX_IMAGE_BYTES) {
            throw new BusinessException(400, "图片不能超过 20MB");
        }
        String ext = sniffImageExt(bytes);
        if (ext == null) {
            throw new BusinessException(400, "图片格式不支持（仅支持 jpg / png / gif / webp）");
        }
        String dir = ("sticker".equals(kind) || "stickers".equals(kind)) ? "stickers" : "post-images";
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path folder = Paths.get(uploadDir, dir);
            Files.createDirectories(folder);
            Files.write(folder.resolve(name), bytes);
        } catch (IOException e) {
            throw new BusinessException(500, "图片保存失败: " + e.getMessage());
        }
        return "/" + dir + "/" + name;
    }

    /** 发帖视频上传（multipart 直传）：≤100MB，mp4 / webm / mov，原样落盘 post-videos/{uuid}.{ext} */
    public String uploadVideo(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(400, "请选择视频");
        }
        if (file.getSize() > MAX_VIDEO_BYTES) {
            throw new BusinessException(400, "视频不能超过 100MB");
        }
        byte[] head;
        try {
            try (InputStream in = file.getInputStream()) {
                head = in.readNBytes(12);
            }
        } catch (IOException e) {
            throw new BusinessException(400, "视频读取失败");
        }
        String ext = sniffVideoExt(head);
        if (ext == null) {
            throw new BusinessException(400, "视频格式不支持（仅支持 mp4 / webm / mov）");
        }
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path folder = Paths.get(uploadDir, "post-videos");
            Files.createDirectories(folder);
            try (InputStream in = file.getInputStream()) {
                Files.copy(in, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new BusinessException(500, "视频保存失败: " + e.getMessage());
        }
        return "/post-videos/" + name;
    }

    /** 上传表情到公共库（图片解码与落盘不在事务内占数据库连接） */
    public Sticker uploadSticker(UploadImageRequest req, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        String path = uploadImage(req, "sticker");
        String name = req.getName() == null || req.getName().isBlank() ? "表情" : req.getName().trim();
        if (name.length() > 60) {
            name = name.substring(0, 60);
        }
        composerMapper.insertSticker(userId, name, path);
        return composerMapper.selectMyStickers(userId, 1).stream().findFirst().orElse(null);
    }

    /** 把聊天里别人发的表情包收藏进自己的表情库（复用原文件路径，按用户去重） */
    @Transactional
    public Sticker saveSticker(Long userId, String rawImage, String rawName) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        String image = rawImage == null ? "" : rawImage.trim();
        boolean safePath = (image.startsWith("/stickers/") || image.startsWith("/post-images/"))
                && !image.contains("..") && !image.contains(" ") && image.length() <= 200;
        if (!safePath) {
            throw new BusinessException(400, "无效的表情图片路径");
        }
        Sticker existing = composerMapper.findStickerByUserAndImage(userId, image);
        if (existing != null) return existing;
        String name = rawName == null || rawName.isBlank() ? "表情" : rawName.trim();
        if (name.length() > 60) name = name.substring(0, 60);
        composerMapper.insertSticker(userId, name, image);
        return composerMapper.findStickerByUserAndImage(userId, image);
    }

    public List<Sticker> listStickers(int limit, boolean mine, Long userId) {
        int safe = Math.min(200, Math.max(1, limit));
        if (mine) {
            if (userId == null) throw new BusinessException(401, "请先登录");
            return composerMapper.selectMyStickers(userId, safe);
        }
        return composerMapper.selectStickers(safe);
    }

    /** 建投票（发帖时调用），返回 pollId */
    public Long createPoll(Long postId, CreatePollRequest req) {
        if (req == null || req.getOptions() == null || req.getOptions().size() < 2) {
            throw new BusinessException(400, "投票至少需要两个选项");
        }
        List<String> labels = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String raw : req.getOptions()) {
            String s = raw == null ? "" : raw.trim();
            if (s.isEmpty() || s.length() > 120) {
                throw new BusinessException(400, "投票选项需为 1-120 字");
            }
            if (seen.add(s)) labels.add(s);
        }
        if (labels.size() < 2) {
            throw new BusinessException(400, "投票选项不能重复");
        }
        int h = req.getDurationH() == null ? 24 : Math.min(720, Math.max(1, req.getDurationH()));
        composerMapper.insertPoll(postId, h);
        Long pollId = composerMapper.selectPollId(postId);
        for (int i = 0; i < labels.size(); i++) {
            composerMapper.insertPollOption(pollId, labels.get(i), i);
        }
        return pollId;
    }

    /** 投票详情：选项 + 票数 + 截止时间 */
    public Map<String, Object> pollDetail(Long postId, Long userId) {
        Long pollId = composerMapper.selectPollId(postId);
        if (pollId == null) {
            return null;
        }
        Map<String, Object> out = composerMapper.selectPollMeta(pollId);
        out.put("options", composerMapper.selectPollOptions(pollId));
        out.put("voted", userId != null && composerMapper.existsVote(pollId, userId) > 0);
        return out;
    }

    /** 投票：一人一票，不可重复 */
    @Transactional
    public void vote(Long postId, Long optionId, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        Long pollId = composerMapper.selectPollId(postId);
        if (pollId == null) {
            throw BusinessException.notFound("投票");
        }
        if (composerMapper.isPollExpired(pollId) > 0) {
            throw new BusinessException(400, "投票已结束");
        }
        if (composerMapper.existsVote(pollId, userId) > 0) {
            throw new BusinessException(400, "你已经投过票了");
        }
        boolean valid = composerMapper.selectPollOptions(pollId).stream()
                .anyMatch(o -> o.getId().equals(optionId));
        if (!valid) {
            throw new BusinessException(400, "无效的投票选项");
        }
        composerMapper.insertVote(pollId, optionId, userId);

        String href = "/post/" + postId;
        Post post = postMapper.selectReplyMeta(postId);
        Long authorId = post != null ? post.getAuthorId() : null;
        if (authorId != null && !authorId.equals(userId)
                && settingsService.canNotify(authorId, "poll")
                && notificationMapper.existsUnreadByTypeHref(authorId, "poll", href) == 0) {
            notificationMapper.insert(authorId, userId, "poll", "参与了你的投票", href);
        }
        for (Long voterId : composerMapper.selectPollVoters(pollId, userId, 50)) {
            if (voterId == null || voterId.equals(authorId)) continue;
            if (settingsService.canNotify(voterId, "poll")
                    && notificationMapper.existsUnreadByTypeHref(voterId, "poll", href) == 0) {
                notificationMapper.insert(voterId, userId, "poll", "也在你参与的投票中投了一票", href);
            }
        }
    }
}
