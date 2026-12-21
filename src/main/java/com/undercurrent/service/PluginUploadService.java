package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import lombok.RequiredArgsConstructor;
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

/** 插件资源上传：封面图（base64）/ 插件包与安装包（multipart，≤100MB） */
@Service
@RequiredArgsConstructor
public class PluginUploadService {

    @Value("${app.upload.dir:./uploads}")
    private String uploadDir;

    private static final int MAX_COVER_BYTES = 20 * 1024 * 1024;
    private static final long MAX_PACKAGE_BYTES = 100L * 1024 * 1024;

    /** 允许上传的插件包 / 安装包扩展名 */
    private static final Set<String> PACKAGE_EXTS = Set.of(
            "zip", "rar", "7z", "tar", "gz",           // 压缩包
            "exe", "msi", "dmg", "pkg", "appimage"     // 安装包
    );

    /** 封面图：base64 dataUrl，落盘 uploads/plugin-covers/{uuid}.{ext} */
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
            throw new BusinessException(400, "封面图片不能超过 20MB");
        }
        String ext = sniffImageExt(bytes);
        if (ext == null) throw new BusinessException(400, "封面仅支持 jpg / png / gif / webp");
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        save("plugin-covers", name, bytes);
        return "/plugin-covers/" + name;
    }

    /** 插件包/安装包：multipart 直传，落盘 uploads/plugin-files/{uuid}.{ext} */
    public Map<String, String> uploadPackage(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BusinessException(400, "请选择插件包或安装包");
        if (file.getSize() > MAX_PACKAGE_BYTES) throw new BusinessException(400, "文件不能超过 100MB");
        String original = file.getOriginalFilename() == null ? "plugin" : file.getOriginalFilename();
        String ext = extOf(original);
        if (ext == null || !PACKAGE_EXTS.contains(ext)) {
            throw new BusinessException(400, "仅支持 zip / rar / 7z / tar / gz / exe / msi / dmg / pkg / AppImage");
        }
        String name = UUID.randomUUID().toString().replace("-", "") + "." + ext;
        try (InputStream in = file.getInputStream()) {
            Path folder = Paths.get(uploadDir, "plugin-files");
            Files.createDirectories(folder);
            Files.copy(in, folder.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new BusinessException(500, "文件保存失败: " + e.getMessage());
        }
        return Map.of("path", "/plugin-files/" + name, "fileName", original);
    }

    private void save(String dir, String name, byte[] bytes) {
        try {
            Path folder = Paths.get(uploadDir, dir);
            Files.createDirectories(folder);
            Files.write(folder.resolve(name), bytes);
        } catch (IOException e) {
            throw new BusinessException(500, "图片保存失败: " + e.getMessage());
        }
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
