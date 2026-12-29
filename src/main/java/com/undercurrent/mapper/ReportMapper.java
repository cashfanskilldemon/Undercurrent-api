package com.undercurrent.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

@Mapper
public interface ReportMapper {

    @Insert("INSERT INTO report (reporter_id, target_type, target_id, reason, detail, status) " +
            "VALUES (#{reporterId}, #{targetType}, #{targetId}, #{reason}, #{detail}, 'open')")
    int insert(@Param("reporterId") Long reporterId,
               @Param("targetType") String targetType,
               @Param("targetId") Long targetId,
               @Param("reason") String reason,
               @Param("detail") String detail);

    @Select("SELECT id, target_type AS targetType, target_id AS targetId, reason, detail, status, created_at AS createdAt " +
            "FROM report WHERE reporter_id = #{reporterId} ORDER BY created_at DESC LIMIT 50")
    List<Map<String, Object>> selectByReporter(@Param("reporterId") Long reporterId);
}
