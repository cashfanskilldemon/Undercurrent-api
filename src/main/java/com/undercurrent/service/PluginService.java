package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.common.PageResult;
import com.undercurrent.domain.Plugin;
import com.undercurrent.dto.CreatePluginRequest;
import com.undercurrent.mapper.MetaMapper;
import com.undercurrent.mapper.PluginMapper;
import com.undercurrent.vo.PluginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PluginService {

    private final PluginMapper pluginMapper;
    private final MetaMapper metaMapper;

    public PageResult<PluginVO> list(String category, String keyword, Long viewerId, int page, int size) {
        Integer categoryId = null;
        if (category != null && !category.isBlank() && !"全部".equals(category)) {
            categoryId = metaMapper.findCategoryIdByName(category);
            if (categoryId == null) {
                throw new BusinessException(400, "分类不存在: " + category);
            }
        }
        int offset = Math.max(0, (page - 1) * size);
        List<PluginVO> rows = pluginMapper.selectList(categoryId, keyword, viewerId, offset, size);
        long total = pluginMapper.countList(categoryId, keyword, viewerId);
        return PageResult.of(rows, total, page, size);
    }

    public PluginVO detail(Long id) {
        PluginVO vo = pluginMapper.selectDetail(id);
        if (vo == null) {
            throw BusinessException.notFound("插件");
        }
        return vo;
    }

    /** 上传插件：分类名转 id，字段落 plugin 表，返回新插件详情 */
    public PluginVO create(CreatePluginRequest req, Long makerId) {
        if (makerId == null) {
            throw new BusinessException(401, "请先登录再上传插件");
        }
        Integer categoryId = null;
        if (req.getCategory() != null && !req.getCategory().isBlank() && !"全部".equals(req.getCategory())) {
            categoryId = metaMapper.findCategoryIdByName(req.getCategory().trim());
            if (categoryId == null) {
                throw new BusinessException(400, "分类不存在: " + req.getCategory());
            }
        }

        Plugin p = new Plugin();
        p.setMakerId(makerId);
        p.setName(req.getName().trim());
        p.setCategoryId(categoryId);
        p.setPrice(req.getPrice() == null ? BigDecimal.ZERO : req.getPrice());
        p.setFormats(join(req.getFormats()));
        p.setOs(join(req.getOs()));
        p.setVersion(trimToNull(req.getVersion()));
        p.setFileSize(trimToNull(req.getFileSize()));
        p.setHue(req.getHue() == null ? 0 : Math.max(0, Math.min(360, req.getHue())));
        p.setKnobs(req.getKnobs() == null ? 0 : Math.max(0, Math.min(8, req.getKnobs())));
        p.setTagline(trimToNull(req.getTagline()));
        List<String> covers = req.getCovers() == null ? List.of()
                : req.getCovers().stream().filter(s -> s != null && !s.isBlank()).map(String::trim).distinct().limit(9).toList();
        String firstCover = !covers.isEmpty() ? covers.get(0) : trimToNull(req.getCover());
        p.setCover(firstCover);
        p.setCovers(!covers.isEmpty() ? String.join(",", covers) : firstCover);
        p.setFilePath(trimToNull(req.getFilePath()));
        p.setFileName(trimToNull(req.getFileName()));
        p.setDescription(trimToNull(req.getDescription()));
        pluginMapper.insert(p);
        return detail(p.getId());
    }

    /** 编辑插件（仅作者） */
    public PluginVO update(Long id, CreatePluginRequest req, Long makerId) {
        if (makerId == null) {
            throw new BusinessException(401, "请先登录");
        }
        PluginVO existing = pluginMapper.selectDetail(id);
        if (existing == null) {
            throw BusinessException.notFound("插件");
        }
        if (existing.getMaker() == null || !makerId.equals(existing.getMaker().getId())) {
            throw new BusinessException(403, "只能编辑自己上传的插件");
        }
        if (req.getName() == null || req.getName().trim().isEmpty()) {
            throw new BusinessException(400, "插件名不能为空");
        }
        Integer categoryId = null;
        String catName = req.getCategory() != null ? req.getCategory() : existing.getCategory();
        if (catName != null && !catName.isBlank() && !"全部".equals(catName)) {
            categoryId = metaMapper.findCategoryIdByName(catName.trim());
            if (categoryId == null) {
                throw new BusinessException(400, "分类不存在: " + catName);
            }
        }
        Plugin p = new Plugin();
        p.setId(id);
        p.setMakerId(makerId);
        p.setName(req.getName().trim());
        p.setCategoryId(categoryId);
        p.setFormats(req.getFormats() != null ? join(req.getFormats()) : join(existing.getFormats()));
        p.setOs(req.getOs() != null ? join(req.getOs()) : join(existing.getOs()));
        p.setVersion(req.getVersion() != null ? trimToNull(req.getVersion()) : existing.getVersion());
        p.setFileSize(req.getFileSize() != null ? trimToNull(req.getFileSize()) : existing.getSize());
        p.setTagline(req.getTagline() != null ? trimToNull(req.getTagline()) : existing.getTagline());
        List<String> covers = req.getCovers() != null
                ? req.getCovers().stream().filter(s -> s != null && !s.isBlank()).map(String::trim).distinct().limit(9).toList()
                : (existing.getCovers() != null ? existing.getCovers() : List.of());
        String firstCover = !covers.isEmpty() ? covers.get(0) : (req.getCover() != null ? trimToNull(req.getCover()) : existing.getCover());
        p.setCover(firstCover);
        p.setCovers(!covers.isEmpty() ? String.join(",", covers) : firstCover);
        p.setFilePath(req.getFilePath() != null ? trimToNull(req.getFilePath()) : existing.getFilePath());
        p.setFileName(req.getFileName() != null ? trimToNull(req.getFileName()) : existing.getFileName());
        p.setDescription(req.getDescription() != null ? trimToNull(req.getDescription()) : existing.getDescription());
        pluginMapper.updateByMaker(p);
        return detail(id);
    }

    @Transactional
    public int recordDownload(Long id) {
        if (pluginMapper.selectDownloads(id) == null) {
            throw BusinessException.notFound("插件");
        }
        pluginMapper.addDownloads(id);
        return pluginMapper.selectDownloads(id);
    }

    public void delete(Long id, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        PluginVO existing = pluginMapper.selectDetail(id);
        if (existing == null) {
            throw BusinessException.notFound("插件");
        }
        int deleted = pluginMapper.deleteByMaker(id, userId);
        if (deleted == 0) {
            throw new BusinessException(403, "只能删除自己上传的插件");
        }
    }

    private static String join(List<String> list) {
        if (list == null || list.isEmpty()) return null;
        return list.stream().map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.joining(","));
    }

    private static String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
