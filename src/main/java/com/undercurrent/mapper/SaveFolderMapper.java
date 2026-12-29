package com.undercurrent.mapper;

import com.undercurrent.vo.PostVO;
import com.undercurrent.vo.SaveFolderVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SaveFolderMapper {

    List<SaveFolderVO> selectFolders(@Param("userId") Long userId);

    int countDefault(@Param("userId") Long userId);

    int countByUser(@Param("userId") Long userId);

    int existsName(@Param("userId") Long userId,
                   @Param("name") String name,
                   @Param("excludeId") Long excludeId);

    Long selectOwnerId(@Param("id") Long id);

    int insert(@Param("userId") Long userId,
               @Param("name") String name,
               @Param("sortOrder") int sortOrder);

    Long selectLatestId(@Param("userId") Long userId);

    SaveFolderVO selectById(@Param("id") Long id, @Param("userId") Long userId);

    int rename(@Param("id") Long id,
               @Param("userId") Long userId,
               @Param("name") String name);

    int clearFolderRefs(@Param("folderId") Long folderId, @Param("userId") Long userId);

    int deleteByOwner(@Param("id") Long id, @Param("userId") Long userId);

    int upsertSaveFolder(@Param("userId") Long userId,
                         @Param("postId") Long postId,
                         @Param("folderId") Long folderId);

    int updateSaveFolder(@Param("userId") Long userId,
                         @Param("postId") Long postId,
                         @Param("folderId") Long folderId);

    List<PostVO> selectPostsByFolder(@Param("viewerId") Long viewerId,
                                     @Param("folderId") Long folderId,
                                     @Param("limit") int limit);
}
