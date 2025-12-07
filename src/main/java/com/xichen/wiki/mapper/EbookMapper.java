package com.xichen.wiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.xichen.wiki.entity.Ebook;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 电子书Mapper接口
 */
@Mapper
public interface EbookMapper extends BaseMapper<Ebook> {
    
    /**
     * 获取电子书统计信息（使用SQL聚合函数优化）
     * 
     * @param userId 用户ID
     * @param startOfMonth 月初时间
     * @return 统计信息Map，包含：totalCount, favoriteCount, totalFileSize, totalPages, monthlyNewCount
     */
    @Select("SELECT " +
            "COUNT(*) as totalCount, " +
            "SUM(CASE WHEN is_favorite = 1 THEN 1 ELSE 0 END) as favoriteCount, " +
            "COALESCE(SUM(file_size), 0) as totalFileSize, " +
            "COALESCE(SUM(page_count), 0) as totalPages, " +
            "COUNT(CASE WHEN created_at >= #{startOfMonth} THEN 1 END) as monthlyNewCount " +
            "FROM ebooks " +
            "WHERE user_id = #{userId} AND deleted = 0")
    Map<String, Object> selectEbookStatistics(@Param("userId") Long userId, 
                                               @Param("startOfMonth") LocalDateTime startOfMonth);
}

