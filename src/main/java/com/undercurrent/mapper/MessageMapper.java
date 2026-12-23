package com.undercurrent.mapper;

import com.undercurrent.vo.ConversationVO;
import com.undercurrent.vo.DirectMessageVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface MessageMapper {

    List<ConversationVO> selectConversations(@Param("userId") Long userId);

    ConversationVO selectConversationById(@Param("id") Long id, @Param("userId") Long userId);

    Map<String, Object> selectConversationParticipants(@Param("id") Long id);

    Long selectConversationIdByPair(@Param("userA") Long userA, @Param("userB") Long userB);

    int insertConversationIgnore(@Param("userA") Long userA, @Param("userB") Long userB);

    int countBlockEitherWay(@Param("u1") Long u1, @Param("u2") Long u2);

    int countFollow(@Param("followerId") Long followerId, @Param("followeeId") Long followeeId);

    int countMessagesBySender(@Param("conversationId") Long conversationId, @Param("senderId") Long senderId);

    List<DirectMessageVO> selectMessagesAfter(@Param("conversationId") Long conversationId,
                                              @Param("afterId") Long afterId,
                                              @Param("limit") int limit);

    List<DirectMessageVO> selectMessagesBefore(@Param("conversationId") Long conversationId,
                                               @Param("beforeId") Long beforeId,
                                               @Param("limit") int limit);

    List<DirectMessageVO> selectRecentMessages(@Param("conversationId") Long conversationId,
                                               @Param("limit") int limit);

    int insertMessage(DirectMessageVO message);

    DirectMessageVO selectMessageById(@Param("id") Long id);

    int touchConversation(@Param("id") Long id);

    int markRead(@Param("conversationId") Long conversationId, @Param("readerId") Long readerId);

    int countUnread(@Param("userId") Long userId);
}
