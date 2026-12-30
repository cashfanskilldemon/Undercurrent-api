package com.undercurrent.mapper;

import com.undercurrent.domain.Post;
import com.undercurrent.domain.PostReply;
import com.undercurrent.vo.ReplyVO;
import com.undercurrent.vo.PostVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PostMapper {

    /** 列表：支持按频道、所属模块（home/discussion）、关键词、标签过滤；viewerId 用于标记 liked/saved 与关注流 */
    List<PostVO> selectList(@Param("channelId") Integer channelId,
                              @Param("entryType") String entryType,
                              @Param("keyword") String keyword,
                              @Param("tag") String tag,
                              @Param("authorId") Long authorId,
                              @Param("viewerId") Long viewerId,
                              @Param("following") Boolean following,
                              @Param("offset") int offset,
                              @Param("size") int size);

    long countList(@Param("channelId") Integer channelId,
                   @Param("entryType") String entryType,
                   @Param("keyword") String keyword,
                   @Param("tag") String tag,
                   @Param("authorId") Long authorId,
                   @Param("viewerId") Long viewerId,
                   @Param("following") Boolean following);

    PostVO selectDetail(@Param("id") Long id, @Param("viewerId") Long viewerId);

    List<ReplyVO> selectReplies(@Param("postId") Long postId, @Param("viewerId") Long viewerId);

    ReplyVO selectReplyById(@Param("id") Long id, @Param("viewerId") Long viewerId);

    Post selectReplyMeta(@Param("id") Long id);

    PostReply selectReplyByIdRaw(@Param("id") Long id);

    int insertReply(PostReply reply);

    int deleteReply(@Param("id") Long id, @Param("postId") Long postId, @Param("userId") Long userId);

    int addReplyLikeCount(@Param("id") Long id, @Param("delta") int delta);

    int insertReplyLike(@Param("userId") Long userId, @Param("replyId") Long replyId);

    int deleteReplyLike(@Param("userId") Long userId, @Param("replyId") Long replyId);

    int existsReplyLike(@Param("userId") Long userId, @Param("replyId") Long replyId);

    Integer selectReplyLikesCount(@Param("id") Long id);

    int insert(Post post);

    int insertTags(@Param("postId") Long postId, @Param("tags") List<String> tags);

    int updatePost(Post post);

    int deleteTags(@Param("postId") Long postId);

    int deleteReplyLikesByPost(@Param("postId") Long postId);

    int deleteRepliesByPost(@Param("postId") Long postId);

    int deleteLikesByPost(@Param("postId") Long postId);

    int deleteSavesByPost(@Param("postId") Long postId);

    int deletePollVotesByPost(@Param("postId") Long postId);

    int deletePollOptionsByPost(@Param("postId") Long postId);

    int deletePollByPost(@Param("postId") Long postId);

    int clearDmPostRef(@Param("postId") Long postId);

    int clearQuotedPostRef(@Param("postId") Long postId);

    int deleteRestrictsByPost(@Param("postId") Long postId);

    int insertRestrict(@Param("userId") Long userId, @Param("postId") Long postId);

    int deleteRestrict(@Param("userId") Long userId, @Param("postId") Long postId);

    int existsRestrict(@Param("userId") Long userId, @Param("postId") Long postId);

    int addRestrictCount(@Param("id") Long id, @Param("delta") int delta);

    Integer selectRestrictCount(@Param("id") Long id);

    int deletePost(@Param("id") Long id, @Param("authorId") Long authorId);

    /** 点赞数增减，delta 为 +1 / -1 */
    int addLikeCount(@Param("id") Long id, @Param("delta") int delta);

    int addReplyCount(@Param("id") Long id, @Param("delta") int delta);

    int addRepostCount(@Param("id") Long id, @Param("delta") int delta);

    int insertLike(@Param("userId") Long userId, @Param("postId") Long postId);

    int deleteLike(@Param("userId") Long userId, @Param("postId") Long postId);

    int existsLike(@Param("userId") Long userId, @Param("postId") Long postId);

    int insertSave(@Param("userId") Long userId, @Param("postId") Long postId);

    int deleteSave(@Param("userId") Long userId, @Param("postId") Long postId);

    int existsSave(@Param("userId") Long userId, @Param("postId") Long postId);

    Integer selectLikesCount(@Param("id") Long id);

    /**
     * 引用选择器的候选帖子。
     * tab = saved(我收藏的) / liked(我点赞的) / mine(我发的)
     */
    List<PostVO> selectCandidates(@Param("viewerId") Long viewerId,
                                  @Param("tab") String tab,
                                  @Param("limit") int limit);
}
