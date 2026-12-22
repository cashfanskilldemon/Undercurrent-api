package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** 作品资源上传：封面图（base64，≤10MB）/ 音频流式落盘（multipart，≤50MB） */
@Service
public class TrackUploadService {

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    private static final int MAX_COVER_BYTES = 10 * 1024 * 1024;
    private static final long MAX_AUDIO_BYTES = 50L * 1024 * 1024;

    private static final Set<String> AUDIO_EXTS = Set.of("mp3", "wav", "flac", "m4a", "ogg", "aac");

    /** 封面图：base64 dataUrl → uploads/track-covers/{uuid}.{ext} */
    public String uploadCover(Map<String, String> req) {
        String data = req == null ? null : req.get("data");
        if (data == null || data.isBlank()) throw new BusinessException(400, "请选择封面图片");
        int comma = data.indexOf(',');
        if (data.startsWith("data:") && comma > 0) data = data.substring(comma + 1);
        byte[] bytes;
        try {
            bytes = Base64.getDecoder().decode(data);
        } catch (IllegalArgumentException e) {
            throw new BusinessException(400, "封面图片数据格式错误");
        }
        if (bytes.length == 0 || bytes.length > MAX_COVER_BYTES) {
            throw new BusinessException(400, "封面图片不能超过 10MB");
        }
        String ext = sniffImageExt(bytes);
        if (ext == null) throw new BusinessException(400, "封面仅支持 jpg / png / gif / webp");
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try {
            Path folder = Paths.get(uploadDir, "track-covers");
            Files.createDirectories(folder);
            Files.write(folder.resolve(name), bytes);
        } catch (IOException e) {
            throw new BusinessException(500, "封面保存失败: " + e.getMessage());
        }
        return "/track-covers/" + name;
    }

    /** 音频文件：流式 copy 落盘（不把整首 WAV 读进 JVM 堆）→ uploads/track-audio/{uuid}.{ext} */
    public Map<String, Object> uploadAudio(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BusinessException(400, "请选择音频文件");
        if (file.getSize() > MAX_AUDIO_BYTES) throw new BusinessException(400, "音频不能超过 50MB");
        String rawName = file.getOriginalFilename() == null ? "track.mp3" : file.getOriginalFilename();
        // 只保留文件名末尾段，避免客户端带目录分隔符
        String original = Paths.get(rawName).getFileName().toString();
        if (original.length() > 120) original = original.substring(original.length() - 120);
        String ext = extOf(original);
        if (ext == null || !AUDIO_EXTS.contains(ext)) {
            throw new BusinessException(400, "仅支持 mp3 / wav / flac / m4a / ogg / aac");
        }
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try (InputStream in = file.getInputStream()) {
            Path folder = Paths.get(uploadDir, "track-audio");
            Files.createDirectories(folder);
            Files.copy(in, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BusinessException(500, "音频保存失败: " + e.getMessage());
        }
        return Map.of(
                "path", "/track-audio/" + name,
                "fileName", original,
                "fileSize", file.getSize()
        );
    }

    private static String extOf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 || dot == name.length() - 1 ? null : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String sniffImageExt(byte[] b) {
        if (b.length > 12 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8) return "jpg";
        if (b.length > 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "png";
        if (b.length > 6 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F') return "gif";
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "webp";
        return null;
    }
}
