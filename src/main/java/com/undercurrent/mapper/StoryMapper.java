package com.undercurrent.mapper;

import com.undercurrent.domain.Story;
import com.undercurrent.vo.StoryVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface StoryMapper {

    List<StoryVO> selectByUser(@Param("userId") Long userId);

    List<StoryVO> selectFeed(@Param("viewerId") Long viewerId, @Param("limit") int limit);

    StoryVO selectById(@Param("id") Long id);

    int insert(Story story);

    int deleteById(@Param("id") Long id, @Param("userId") Long userId);
}
