package com.undercurrent.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ReportMapper {

    @Insert("INSERT INTO report (reporter_id, target_type, target_id, reason, detail, status) " +
            "VALUES (#{reporterId}, #{targetType}, #{targetId}, #{reason}, #{detail}, 'open')")
    int insert(@Param("reporterId") Long reporterId,
               @Param("targetType") String targetType,
               @Param("targetId") Long targetId,
               @Param("reason") String reason,
               @Param("detail") String detail);
}
