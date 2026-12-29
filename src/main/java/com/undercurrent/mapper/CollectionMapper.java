package com.undercurrent.mapper;

import com.undercurrent.vo.CollectionVO;
import com.undercurrent.vo.TrackVO;
import com.undercurrent.vo.UserVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface CollectionMapper {

    List<CollectionVO> selectList(@Param("kind") String kind,
                                  @Param("ownerId") Long ownerId,
                                  @Param("mine") boolean mine,
                                  @Param("saved") boolean saved,
                                  @Param("savedByUserId") Long savedByUserId,
                                  @Param("trackId") Long trackId,
                                  @Param("viewerId") Long viewerId,
                                  @Param("limit") int limit);

    CollectionVO selectDetail(@Param("id") Long id, @Param("viewerId") Long viewerId);

    List<TrackVO> selectTracks(@Param("collectionId") Long collectionId, @Param("viewerId") Long viewerId);

    List<UserVO> selectLikers(@Param("collectionId") Long collectionId, @Param("limit") int limit);

    List<CollectionVO> selectMoreByOwner(@Param("ownerId") Long ownerId,
                                         @Param("excludeId") Long excludeId,
                                         @Param("viewerId") Long viewerId,
                                         @Param("limit") int limit);

    int insert(@Param("ownerId") Long ownerId,
               @Param("kind") String kind,
               @Param("title") String title,
               @Param("description") String description,
               @Param("cover") String cover,
               @Param("visibility") String visibility);

    int updateByOwner(@Param("id") Long id,
                      @Param("ownerId") Long ownerId,
                      @Param("kind") String kind,
                      @Param("title") String title,
                      @Param("description") String description,
                      @Param("cover") String cover,
                      @Param("visibility") String visibility);

    Long selectLatestId(@Param("ownerId") Long ownerId);

    Long selectOwnerId(@Param("id") Long id);

    int deleteTracksByCollection(@Param("collectionId") Long collectionId);

    int deleteLikesByCollection(@Param("collectionId") Long collectionId);

    int deleteByOwner(@Param("id") Long id, @Param("ownerId") Long ownerId);

    int nextSortOrder(@Param("collectionId") Long collectionId);

    int insertTrack(@Param("collectionId") Long collectionId,
                    @Param("trackId") Long trackId,
                    @Param("sortOrder") int sortOrder);

    int deleteTrack(@Param("collectionId") Long collectionId, @Param("trackId") Long trackId);

    int countTracks(@Param("collectionId") Long collectionId);

    int touchUpdatedAt(@Param("collectionId") Long collectionId);

    int existsLike(@Param("collectionId") Long collectionId, @Param("userId") Long userId);

    int insertLike(@Param("collectionId") Long collectionId, @Param("userId") Long userId);

    int deleteLike(@Param("collectionId") Long collectionId, @Param("userId") Long userId);

    int countLikes(@Param("collectionId") Long collectionId);
}
