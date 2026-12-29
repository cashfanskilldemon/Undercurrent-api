package com.undercurrent.mapper;

import com.undercurrent.domain.Track;
import com.undercurrent.vo.TrackCommentVO;
import com.undercurrent.vo.TrackVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TrackMapper {

    /** sort: latest(默认) / plays / likes */
    List<TrackVO> selectList(@Param("genreId") Integer genreId,
                             @Param("keyword") String keyword,
                             @Param("artistId") Long artistId,
                             @Param("following") boolean following,
                             @Param("bpmMin") Integer bpmMin,
                             @Param("bpmMax") Integer bpmMax,
                             @Param("sort") String sort,
                             @Param("viewerId") Long viewerId,
                             @Param("offset") int offset,
                             @Param("size") int size);

    long countList(@Param("genreId") Integer genreId,
                   @Param("keyword") String keyword,
                   @Param("artistId") Long artistId,
                   @Param("following") boolean following,
                   @Param("bpmMin") Integer bpmMin,
                   @Param("bpmMax") Integer bpmMax,
                   @Param("viewerId") Long viewerId);

    TrackVO selectDetail(@Param("id") Long id, @Param("viewerId") Long viewerId);

    int addPlays(@Param("id") Long id);

    int addLikeCount(@Param("id") Long id, @Param("delta") int delta);

    int insertLike(@Param("userId") Long userId, @Param("trackId") Long trackId);

    int deleteLike(@Param("userId") Long userId, @Param("trackId") Long trackId);

    int existsLike(@Param("userId") Long userId, @Param("trackId") Long trackId);

    Integer selectLikesCount(@Param("id") Long id);

    /** 上传作品 */
    int insert(Track track);

    int insertTags(@Param("trackId") Long trackId, @Param("tags") List<String> tags);

    int updateTrack(Track track);

    int deleteTags(@Param("trackId") Long trackId);

    int deleteCommentReactionsByTrack(@Param("trackId") Long trackId);

    int deleteCommentsByTrack(@Param("trackId") Long trackId);

    int deleteLikesByTrack(@Param("trackId") Long trackId);

    int clearDmTrackRef(@Param("trackId") Long trackId);

    int clearPostAttachmentTrackRef(@Param("trackId") Long trackId);

    int clearPostMusicTrackRef(@Param("trackId") Long trackId);

    List<TrackVO> selectLikedByUser(@Param("userId") Long userId, @Param("limit") int limit);

    int deleteFromCollections(@Param("trackId") Long trackId);

    int deleteTrack(@Param("id") Long id, @Param("artistId") Long artistId);

    List<TrackCommentVO> selectComments(@Param("trackId") Long trackId, @Param("viewerId") Long viewerId);

    int insertComment(@Param("trackId") Long trackId,
                      @Param("userId") Long userId,
                      @Param("parentId") Long parentId,
                      @Param("atSec") Integer atSec,
                      @Param("body") String body);

    int addCommentsCount(@Param("id") Long id, @Param("delta") int delta);

    int deleteComment(@Param("id") Long id, @Param("trackId") Long trackId, @Param("userId") Long userId);

    Long selectLatestCommentId(@Param("trackId") Long trackId, @Param("userId") Long userId);

    TrackCommentVO selectCommentById(@Param("id") Long id, @Param("viewerId") Long viewerId);

    Long selectArtistId(@Param("id") Long id);

    String selectTitle(@Param("id") Long id);

    Long selectCommentTrackId(@Param("id") Long id);

    String selectCommentReaction(@Param("userId") Long userId, @Param("commentId") Long commentId);

    int upsertCommentReaction(@Param("userId") Long userId,
                              @Param("commentId") Long commentId,
                              @Param("kind") String kind);

    int deleteCommentReaction(@Param("userId") Long userId, @Param("commentId") Long commentId);

    int countCommentReactions(@Param("commentId") Long commentId, @Param("kind") String kind);
}
