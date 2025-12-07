package com.xichen.wiki.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.xichen.wiki.entity.Category;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

/**
 * 分类Mapper接口
 */
@Mapper
public interface CategoryMapper extends BaseMapper<Category> {
    
    /**
     * 获取分类统计信息（使用SQL聚合函数优化）
     * 
     * @param userId 用户ID
     * @param type 分类类型（可为null，如果为null则查询所有类型）
     * @return 统计信息Map，包含：totalCategories, parentCategories, rootCategories
     */
    @Select("SELECT " +
            "COUNT(*) as totalCategories, " +
            "COUNT(CASE WHEN parent_id IS NOT NULL THEN 1 END) as parentCategories, " +
            "COUNT(CASE WHEN parent_id IS NULL THEN 1 END) as rootCategories " +
            "FROM categories " +
            "WHERE user_id = #{userId} AND deleted = 0 " +
            "AND (#{type} IS NULL OR type = #{type})")
    Map<String, Object> selectCategoryStatistics(@Param("userId") Long userId, 
                                                  @Param("type") String type);
}

