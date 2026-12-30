package com.undercurrent.mapper;

import com.undercurrent.domain.Notification;
import com.undercurrent.vo.NotificationVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface NotificationMapper {

    List<NotificationVO> selectList(@Param("recipientId") Long recipientId,
                                    @Param("offset") int offset,
                                    @Param("size") int size);

    long countList(@Param("recipientId") Long recipientId);

    int countUnread(@Param("recipientId") Long recipientId);

    int markRead(@Param("recipientId") Long recipientId, @Param("id") Long id);

    int markAllRead(@Param("recipientId") Long recipientId);

    int existsOwned(@Param("recipientId") Long recipientId, @Param("id") Long id);

    /** 批量取帖子首图或挂载音频封面，供通知右侧缩略图使用 */
    List<Map<String, Object>> selectPostThumbs(@Param("ids") List<Long> ids);

    /** 批量取作品封面，供通知右侧缩略图使用 */
    List<Map<String, Object>> selectTrackThumbs(@Param("ids") List<Long> ids);

    /** 是否已存在同类型同目标的未读通知（避免投票等高频事件刷屏） */
    int existsUnreadByTypeHref(@Param("recipientId") Long recipientId,
                               @Param("type") String type,
                               @Param("href") String href);

    /** 站内通知写入 */
    int insert(@Param("recipientId") Long recipientId,
               @Param("actorId") Long actorId,
               @Param("type") String type,
               @Param("body") String body,
               @Param("href") String href);
}
