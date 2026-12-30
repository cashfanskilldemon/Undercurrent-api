package com.undercurrent.mapper;

import com.undercurrent.domain.PollOption;
import com.undercurrent.domain.Sticker;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/** 发帖工具栏：公共表情库 / 投票 / 帖子扩展字段 */
@Mapper
public interface ComposerMapper {

    // ---- 表情包 ----
    int insertSticker(@Param("uploaderId") Long uploaderId,
                      @Param("name") String name,
                      @Param("image") String image);
    List<Sticker> selectStickers(@Param("limit") int limit);
    List<Sticker> selectMyStickers(@Param("userId") Long userId, @Param("limit") int limit);
    Sticker findStickerByUserAndImage(@Param("userId") Long userId, @Param("image") String image);
    Sticker selectSticker(@Param("id") Long id);

    // ---- 投票 ----
    int insertPoll(@Param("postId") Long postId, @Param("durationH") int durationH);
    Long selectPollId(@Param("postId") Long postId);
    int insertPollOption(@Param("pollId") Long pollId, @Param("label") String label, @Param("sortOrder") int sortOrder);
    List<PollOption> selectPollOptions(@Param("pollId") Long pollId);
    int insertVote(@Param("pollId") Long pollId, @Param("optionId") Long optionId, @Param("userId") Long userId);
    int existsVote(@Param("pollId") Long pollId, @Param("userId") Long userId);
    List<Long> selectPollVoters(@Param("pollId") Long pollId,
                                @Param("excludeUserId") Long excludeUserId,
                                @Param("limit") int limit);

    /** 投票是否已截止 */
    int isPollExpired(@Param("pollId") Long pollId);
    Map<String, Object> selectPollMeta(@Param("pollId") Long pollId);
}
