package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.domain.PollOption;
import com.undercurrent.domain.Sticker;
import com.undercurrent.dto.CreatePollRequest;
import com.undercurrent.dto.UploadImageRequest;
import com.undercurrent.dto.VoteRequest;
import com.undercurrent.mapper.ComposerMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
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

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    private static final int MAX_BYTES = 8 * 1024 * 1024;

    /** 通用图片上传：落盘 uploads/{kind}s/{uuid}.png，返回相对路径供前端拼 API_BASE */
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
        if (bytes.length == 0 || bytes.length > MAX_BYTES) {
            throw new BusinessException(400, "图片不能超过 8MB");
        }
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(bytes));
        } catch (IOException e) {
            image = null;
        }
        if (image == null) {
            throw new BusinessException(400, "图片无法识别");
        }
        String dir = "stickers".equals(kind) ? "stickers" : "post-images";
        String name = UUID.randomUUID().toString().replace("-", "") + ".png";
        try {
            Path folder = Paths.get(uploadDir, dir);
            Files.createDirectories(folder);
            ImageIO.write(image, "png", folder.resolve(name).toFile());
        } catch (IOException e) {
            throw new BusinessException(500, "图片保存失败: " + e.getMessage());
        }
        return "/" + dir + "/" + name;
    }

    /** 上传表情到公共库，返回落库记录 */
    @Transactional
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
        return composerMapper.selectStickers(1).stream().findFirst().orElse(null);
    }

    public List<Sticker> listStickers(int limit) {
        return composerMapper.selectStickers(Math.min(200, Math.max(1, limit)));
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
        if (composerMapper.existsVote(pollId, userId) > 0) {
            throw new BusinessException(400, "你已经投过票了");
        }
        boolean valid = composerMapper.selectPollOptions(pollId).stream()
                .anyMatch(o -> o.getId().equals(optionId));
        if (!valid) {
            throw new BusinessException(400, "无效的投票选项");
        }
        composerMapper.insertVote(pollId, optionId, userId);
    }
}
