package com.undercurrent.service;

import com.undercurrent.common.BusinessException;
import com.undercurrent.domain.Story;
import com.undercurrent.dto.CreateStoryRequest;
import com.undercurrent.mapper.StoryMapper;
import com.undercurrent.vo.StoryVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class StoryService {

    private final StoryMapper storyMapper;

    public List<StoryVO> listByUser(Long targetUserId, Long viewerId) {
        Long uid = targetUserId != null ? targetUserId : viewerId;
        if (uid == null) {
            return List.of();
        }
        return storyMapper.selectByUser(uid);
    }

    public List<StoryVO> listFeed(Long viewerId, int limit) {
        return storyMapper.selectFeed(viewerId, Math.min(200, Math.max(1, limit)));
    }

    @Transactional
    public StoryVO create(CreateStoryRequest req, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        String mediaUrl = req.getMediaUrl().trim();
        String title = req.getTitle() == null || req.getTitle().isBlank() ? "日常" : req.getTitle().trim();
        String kind = "video".equalsIgnoreCase(req.getMediaKind()) || mediaUrl.startsWith("/post-videos/")
                ? "video"
                : "image";
        String caption = req.getCaption() == null || req.getCaption().isBlank() ? null : req.getCaption().trim();

        Story story = new Story();
        story.setUserId(userId);
        story.setTitle(title);
        story.setMediaUrl(mediaUrl);
        story.setMediaKind(kind);
        story.setCaption(caption);
        storyMapper.insert(story);
        return storyMapper.selectById(story.getId());
    }

    @Transactional
    public void delete(Long id, Long userId) {
        if (userId == null) {
            throw new BusinessException(401, "请先登录");
        }
        StoryVO existing = storyMapper.selectById(id);
        if (existing == null) {
            throw new BusinessException(404, "日常不存在");
        }
        if (!userId.equals(existing.getUserId())) {
            throw new BusinessException(403, "只能删除自己的日常");
        }
        storyMapper.deleteById(id, userId);
    }
}
