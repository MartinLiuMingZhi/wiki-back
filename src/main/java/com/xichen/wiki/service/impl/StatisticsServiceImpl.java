package com.xichen.wiki.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.xichen.wiki.entity.*;
import com.xichen.wiki.mapper.*;
import com.xichen.wiki.service.StatisticsService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 统计服务实现类
 */
@Slf4j
@Service
public class StatisticsServiceImpl implements StatisticsService {

    @Autowired
    private DocumentMapper documentMapper;
    
    @Autowired
    private EbookMapper ebookMapper;
    
    @Autowired
    private CategoryMapper categoryMapper;
    
    @Autowired
    private BookmarkMapper bookmarkMapper;
    
    @Autowired
    private UserActivityMapper userActivityMapper;
    
    @Autowired
    private TagMapper tagMapper;

    @Override
    public Map<String, Object> getUserStatistics(Long userId) {
        Map<String, Object> statistics = new HashMap<>();
        
        // 文档统计
        LambdaQueryWrapper<Document> docWrapper = new LambdaQueryWrapper<>();
        docWrapper.eq(Document::getUserId, userId);
        long documentCount = documentMapper.selectCount(docWrapper);
        
        // 电子书统计
        LambdaQueryWrapper<Ebook> ebookWrapper = new LambdaQueryWrapper<>();
        ebookWrapper.eq(Ebook::getUserId, userId);
        long ebookCount = ebookMapper.selectCount(ebookWrapper);
        
        // 书签统计
        LambdaQueryWrapper<Bookmark> bookmarkWrapper = new LambdaQueryWrapper<>();
        bookmarkWrapper.eq(Bookmark::getUserId, userId);
        long bookmarkCount = bookmarkMapper.selectCount(bookmarkWrapper);
        
        // 分类统计
        LambdaQueryWrapper<Category> categoryWrapper = new LambdaQueryWrapper<>();
        categoryWrapper.eq(Category::getUserId, userId);
        long categoryCount = categoryMapper.selectCount(categoryWrapper);
        
        statistics.put("documentCount", documentCount);
        statistics.put("ebookCount", ebookCount);
        statistics.put("bookmarkCount", bookmarkCount);
        statistics.put("categoryCount", categoryCount);
        statistics.put("totalCount", documentCount + ebookCount);
        
        return statistics;
    }

    @Override
    public Map<String, Object> getDocumentStatistics(Long userId) {
        Map<String, Object> statistics = new HashMap<>();
        
        LambdaQueryWrapper<Document> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Document::getUserId, userId);
        
        // 总文档数
        long totalCount = documentMapper.selectCount(wrapper);
        
        // 收藏文档数
        wrapper.eq(Document::getIsFavorite, true);
        long favoriteCount = documentMapper.selectCount(wrapper);
        
        // 重置条件
        wrapper.clear();
        wrapper.eq(Document::getUserId, userId);
        
        // 本月新增文档数
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);
        wrapper.ge(Document::getCreatedAt, startOfMonth);
        long monthlyNewCount = documentMapper.selectCount(wrapper);
        
        statistics.put("totalCount", totalCount);
        statistics.put("favoriteCount", favoriteCount);
        statistics.put("monthlyNewCount", monthlyNewCount);
        
        return statistics;
    }

    public Map<String, Object> getEbookStatistics(Long userId) {
        // 使用SQL聚合函数优化，减少数据库查询次数和内存占用
        LocalDateTime startOfMonth = LocalDateTime.now().withDayOfMonth(1).withHour(0).withMinute(0).withSecond(0);
        Map<String, Object> statistics = ebookMapper.selectEbookStatistics(userId, startOfMonth);
        
        // 转换数据类型（MyBatis返回的数值可能是BigDecimal）
        if (statistics != null) {
            // 确保所有字段都存在
            statistics.putIfAbsent("totalCount", 0L);
            statistics.putIfAbsent("favoriteCount", 0L);
            statistics.putIfAbsent("totalFileSize", 0L);
            statistics.putIfAbsent("totalPages", 0L);
            statistics.putIfAbsent("monthlyNewCount", 0L);
            
            // 转换BigDecimal为Long/Integer（如果需要）
            Object totalFileSize = statistics.get("totalFileSize");
            if (totalFileSize instanceof Number) {
                statistics.put("totalFileSize", ((Number) totalFileSize).longValue());
            }
            Object totalPages = statistics.get("totalPages");
            if (totalPages instanceof Number) {
                statistics.put("totalPages", ((Number) totalPages).intValue());
            }
        } else {
            // 如果查询返回null，返回默认值
            statistics = new HashMap<>();
            statistics.put("totalCount", 0L);
            statistics.put("favoriteCount", 0L);
            statistics.put("totalFileSize", 0L);
            statistics.put("totalPages", 0L);
            statistics.put("monthlyNewCount", 0L);
        }
        
        return statistics;
    }

    public Map<String, Object> getReadingStatistics(Long userId, LocalDateTime startDate, LocalDateTime endDate) {
        Map<String, Object> statistics = new HashMap<>();
        
        LambdaQueryWrapper<Ebook> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Ebook::getUserId, userId)
                .isNotNull(Ebook::getLastReadDate);
        
        if (startDate != null) {
            wrapper.ge(Ebook::getLastReadDate, startDate);
        }
        if (endDate != null) {
            wrapper.le(Ebook::getLastReadDate, endDate);
        }
        
        List<Ebook> readEbooks = ebookMapper.selectList(wrapper);
        
        // 阅读过的电子书数量
        long readCount = readEbooks.size();
        
        // 总阅读页数
        int totalReadPages = readEbooks.stream().mapToInt(Ebook::getLastReadPage).sum();
        
        // 平均阅读进度
        double avgProgress = readEbooks.stream()
                .filter(ebook -> ebook.getPageCount() > 0)
                .mapToDouble(ebook -> (double) ebook.getLastReadPage() / ebook.getPageCount())
                .average()
                .orElse(0.0);
        
        statistics.put("readCount", readCount);
        statistics.put("totalReadPages", totalReadPages);
        statistics.put("avgProgress", Math.round(avgProgress * 100) / 100.0);
        
        return statistics;
    }

    @Override
    public Map<String, Object> getCategoryStatistics(Long userId) {
        Map<String, Object> statistics = new HashMap<>();
        
        // 使用SQL聚合查询优化：分别获取文档分类和电子书分类统计
        Map<String, Object> docStats = categoryMapper.selectCategoryStatistics(userId, "document");
        Map<String, Object> ebookStats = categoryMapper.selectCategoryStatistics(userId, "ebook");
        
        // 提取统计值并转换类型
        long documentCategoryCount = extractLongValue(docStats, "totalCategories");
        long ebookCategoryCount = extractLongValue(ebookStats, "totalCategories");
        
        statistics.put("documentCategoryCount", documentCategoryCount);
        statistics.put("ebookCategoryCount", ebookCategoryCount);
        statistics.put("totalCategoryCount", documentCategoryCount + ebookCategoryCount);
        
        return statistics;
    }
    
    /**
     * 从Map中提取Long值（处理BigDecimal等类型转换）
     */
    private long extractLongValue(Map<String, Object> map, String key) {
        if (map == null) {
            return 0L;
        }
        Object value = map.get(key);
        if (value == null) {
            return 0L;
        }
        if (value instanceof Number) {
            return ((Number) value).longValue();
        }
        try {
            return Long.parseLong(value.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    public Map<String, Object> getStorageStatistics(Long userId) {
        Map<String, Object> statistics = new HashMap<>();
        
        // 电子书文件大小统计
        LambdaQueryWrapper<Ebook> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(Ebook::getUserId, userId);
        List<Ebook> ebooks = ebookMapper.selectList(wrapper);
        
        long totalFileSize = ebooks.stream().mapToLong(Ebook::getFileSize).sum();
        
        // 转换为更易读的格式
        String fileSizeFormatted = formatFileSize(totalFileSize);
        
        statistics.put("totalFileSize", totalFileSize);
        statistics.put("fileSizeFormatted", fileSizeFormatted);
        statistics.put("ebookCount", ebooks.size());
        
        return statistics;
    }

    public Map<String, Object> getActivityStatistics(Long userId, LocalDateTime startDate, LocalDateTime endDate) {
        Map<String, Object> statistics = new HashMap<>();
        
        LambdaQueryWrapper<UserActivity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(UserActivity::getUserId, userId);
        
        if (startDate != null) {
            wrapper.ge(UserActivity::getActivityTime, startDate);
        }
        if (endDate != null) {
            wrapper.le(UserActivity::getActivityTime, endDate);
        }
        
        List<UserActivity> activities = userActivityMapper.selectList(wrapper);
        
        // 按活动类型统计
        Map<String, Long> activityCounts = activities.stream()
                .collect(java.util.stream.Collectors.groupingBy(
                        UserActivity::getActivityType,
                        java.util.stream.Collectors.counting()
                ));
        
        statistics.put("totalActivities", activities.size());
        statistics.put("activityCounts", activityCounts);
        
        return statistics;
    }

    /**
     * 格式化文件大小
     */
    private String formatFileSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024.0));
        return String.format("%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0));
    }
    
    @Override
    public Map<String, Object> getTagStatistics(Long userId) {
        Map<String, Object> statistics = new HashMap<>();
        
        // 获取用户标签总数
        LambdaQueryWrapper<Tag> tagWrapper = new LambdaQueryWrapper<>();
        tagWrapper.eq(Tag::getUserId, userId);
        long totalTags = tagMapper.selectCount(tagWrapper);
        
        // 获取最常用的标签（简化实现）
        List<Tag> popularTags = tagMapper.selectList(tagWrapper);
        
        // 获取标签使用统计（简化实现）
        List<Tag> tagUsageStats = tagMapper.selectList(tagWrapper);
        
        statistics.put("totalTags", totalTags);
        statistics.put("popularTags", popularTags);
        statistics.put("tagUsageStats", tagUsageStats);
        
        return statistics;
    }
}
