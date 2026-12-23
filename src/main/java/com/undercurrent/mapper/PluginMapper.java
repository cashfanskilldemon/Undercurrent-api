package com.undercurrent.mapper;

import com.undercurrent.domain.Plugin;
import com.undercurrent.vo.PluginVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PluginMapper {

    List<PluginVO> selectList(@Param("categoryId") Integer categoryId,
                              @Param("keyword") String keyword,
                              @Param("viewerId") Long viewerId,
                              @Param("offset") int offset,
                              @Param("size") int size);

    long countList(@Param("categoryId") Integer categoryId,
                   @Param("keyword") String keyword,
                   @Param("viewerId") Long viewerId);

    PluginVO selectDetail(@Param("id") Long id);

    /** 新增插件，返回自增 id 写入参数 p.id */
    int insert(Plugin p);

    int updateByMaker(Plugin p);

    int addDownloads(@Param("id") Long id);

    Integer selectDownloads(@Param("id") Long id);

    int deleteByMaker(@Param("id") Long id, @Param("makerId") Long makerId);
}
