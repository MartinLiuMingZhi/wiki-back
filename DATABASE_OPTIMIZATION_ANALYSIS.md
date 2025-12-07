# 数据库优化分析报告

## 一、总体评估

经过对项目的全面分析，发现数据库设计整体良好，使用了InnoDB引擎、UTF8MB4字符集、逻辑删除等最佳实践。但仍存在一些可以优化的地方，主要集中在**索引优化**、**查询性能优化**和**数据维护策略**三个方面。

---

## 二、索引优化建议

### 2.1 缺失的联合索引

#### 问题1：`documents` 表缺少联合索引
**当前状态**：
- 有单独的 `idx_user_id`、`idx_category_id`、`idx_created_at` 索引
- 但查询经常同时使用 `user_id + deleted + created_at` 或 `user_id + deleted + updated_at`

**优化建议**：
```sql
-- 为常用查询组合添加联合索引
ALTER TABLE documents ADD INDEX idx_user_deleted_updated (user_id, deleted, updated_at);
ALTER TABLE documents ADD INDEX idx_user_deleted_created (user_id, deleted, created_at);
ALTER TABLE documents ADD INDEX idx_user_category_deleted (user_id, category_id, deleted);
```

**影响查询**：
- `DocumentServiceImpl.getUserDocuments()` - 按用户查询文档列表
- `SearchServiceImpl.searchDocuments()` - 搜索文档
- `StatisticsServiceImpl.getDocumentStatistics()` - 文档统计

#### 问题2：`ebooks` 表缺少联合索引
**当前状态**：
- 有单独的索引，但缺少常用查询组合的联合索引

**优化建议**：
```sql
ALTER TABLE ebooks ADD INDEX idx_user_deleted_created (user_id, deleted, created_at);
ALTER TABLE ebooks ADD INDEX idx_user_category_deleted (user_id, category_id, deleted);
ALTER TABLE ebooks ADD INDEX idx_user_favorite (user_id, is_favorite, deleted);
```

**影响查询**：
- `EbookServiceImpl.getUserEbooks()` - 获取用户电子书列表
- `EbookServiceImpl.getRecentReadEbooks()` - 最近阅读的电子书

#### 问题3：`categories` 表缺少联合索引
**当前状态**：
- 有 `idx_user_id`、`idx_type`、`idx_parent_id`，但缺少组合索引

**优化建议**：
```sql
ALTER TABLE categories ADD INDEX idx_user_type_deleted (user_id, type, deleted);
ALTER TABLE categories ADD INDEX idx_user_parent_type (user_id, parent_id, type, deleted);
```

**影响查询**：
- `CategoryServiceImpl.getCategoryTree()` - 构建分类树
- `CategoryServiceImpl.getUserCategories()` - 获取用户分类列表

#### 问题4：`user_activity` 表缺少联合索引
**当前状态**：
- 有单独的索引，但查询经常按 `user_id + activity_time` 或 `user_id + activity_type` 查询

**优化建议**：
```sql
ALTER TABLE user_activity ADD INDEX idx_user_time (user_id, activity_time);
ALTER TABLE user_activity ADD INDEX idx_user_type_time (user_id, activity_type, activity_time);
```

**影响查询**：
- `StatisticsServiceImpl.getActivityStatistics()` - 活动统计

#### 问题5：`bookmarks` 表缺少联合索引
**当前状态**：
- 有 `UNIQUE KEY uk_ebook_page_user`，但缺少按用户查询的优化索引

**优化建议**：
```sql
ALTER TABLE bookmarks ADD INDEX idx_user_deleted_created (user_id, deleted, created_at);
```

**影响查询**：
- `BookmarkServiceImpl.getUserBookmarks()` - 获取用户书签列表

#### 问题6：`document_tags` 表缺少反向索引
**当前状态**：
- 只有主键 `(document_id, tag_id)`
- 但 `SearchServiceImpl.getDocumentIdsByTags()` 需要按 `tag_id` 查询

**优化建议**：
```sql
ALTER TABLE document_tags ADD INDEX idx_tag_id (tag_id);
```

**影响查询**：
- `SearchServiceImpl.advancedSearchDocuments()` - 高级搜索中的标签筛选

#### 问题7：`verification_codes` 表索引优化
**当前状态**：
- 有 `idx_email_type` 联合索引，但查询条件还包括 `used` 和 `expire_time`

**优化建议**：
```sql
-- 优化验证码查询索引
ALTER TABLE verification_codes ADD INDEX idx_email_type_used_expire (email, type, used, expire_time);
```

**影响查询**：
- `VerificationCodeMapper.findValidCodeByEmailAndType()` - 查找有效验证码

---

## 三、查询性能优化

### 3.1 标签筛选查询优化（高优先级）

**问题位置**：`SearchServiceImpl.getDocumentIdsByTags()`

**当前实现**：
```java
private List<Long> getDocumentIdsByTags(Long[] tagIds) {
    LambdaQueryWrapper<DocumentTag> wrapper = new LambdaQueryWrapper<>();
    wrapper.in(DocumentTag::getTagId, Arrays.asList(tagIds));
    wrapper.select(DocumentTag::getDocumentId);
    List<DocumentTag> documentTags = documentTagMapper.selectList(wrapper);
    return documentTags.stream()
            .map(DocumentTag::getDocumentId)
            .distinct()
            .collect(Collectors.toList());
}
```

**问题分析**：
1. 先查询 `document_tags` 表获取文档ID列表
2. 然后在 `documents` 表中使用 `IN` 查询
3. 当标签数量多时，`IN` 子句可能很长，性能较差

**优化方案**：
使用 `JOIN` 查询替代子查询，在数据库层面完成关联：

```java
// 在 DocumentMapper 中添加方法
@Select("SELECT DISTINCT d.id FROM documents d " +
        "INNER JOIN document_tags dt ON d.id = dt.document_id " +
        "WHERE d.user_id = #{userId} AND d.deleted = 0 " +
        "AND dt.tag_id IN " +
        "<foreach collection='tagIds' item='tagId' open='(' separator=',' close=')'>" +
        "#{tagId}" +
        "</foreach> " +
        "GROUP BY d.id " +
        "HAVING COUNT(DISTINCT dt.tag_id) = #{tagCount}")
List<Long> selectDocumentIdsByTags(@Param("userId") Long userId, 
                                   @Param("tagIds") Long[] tagIds,
                                   @Param("tagCount") int tagCount);
```

**预期效果**：
- 减少数据库往返次数（从2次减少到1次）
- 利用数据库索引优化JOIN性能
- 支持多标签AND查询（需要所有标签都匹配）

### 3.2 统计查询优化

**问题位置**：`StatisticsServiceImpl.getEbookStatistics()`

**当前实现**：
```java
List<Ebook> ebooks = ebookMapper.selectList(wrapper);
long totalFileSize = ebooks.stream().mapToLong(Ebook::getFileSize).sum();
int totalPages = ebooks.stream().mapToInt(Ebook::getPageCount).sum();
```

**问题分析**：
- 查询所有电子书记录到内存，然后在Java中计算
- 当电子书数量多时，内存占用大，性能差

**优化方案**：
使用SQL聚合函数在数据库层面计算：

```java
// 在 EbookMapper 中添加方法
@Select("SELECT " +
        "COUNT(*) as totalCount, " +
        "SUM(CASE WHEN is_favorite = 1 THEN 1 ELSE 0 END) as favoriteCount, " +
        "SUM(file_size) as totalFileSize, " +
        "SUM(page_count) as totalPages, " +
        "COUNT(CASE WHEN created_at >= #{startOfMonth} THEN 1 END) as monthlyNewCount " +
        "FROM ebooks " +
        "WHERE user_id = #{userId} AND deleted = 0")
Map<String, Object> selectEbookStatistics(@Param("userId") Long userId, 
                                          @Param("startOfMonth") LocalDateTime startOfMonth);
```

**预期效果**：
- 减少数据传输量（只返回统计结果，不返回所有记录）
- 利用数据库聚合函数，性能更好
- 减少内存占用

### 3.3 批量删除优化

**问题位置**：`TagServiceImpl.batchDeleteTags()`

**当前实现**：
```java
for (Long tagId : tagIds) {
    deleteTag(tagId, userId);
}
```

**问题分析**：
- 在循环中调用 `deleteTag()`，每次都会执行多次数据库操作
- 存在N+1查询问题

**优化方案**：
使用批量删除：

```java
@Override
@Transactional
public boolean batchDeleteTags(Long[] tagIds, Long userId) {
    if (tagIds == null || tagIds.length == 0) {
        return false;
    }
    
    // 验证权限：确保所有标签都属于该用户
    LambdaQueryWrapper<Tag> checkWrapper = new LambdaQueryWrapper<>();
    checkWrapper.in(Tag::getId, Arrays.asList(tagIds))
                .eq(Tag::getUserId, userId);
    long validCount = tagMapper.selectCount(checkWrapper);
    
    if (validCount != tagIds.length) {
        throw new BusinessException("部分标签不存在或无权限删除");
    }
    
    // 批量删除
    LambdaQueryWrapper<Tag> deleteWrapper = new LambdaQueryWrapper<>();
    deleteWrapper.in(Tag::getId, Arrays.asList(tagIds))
                 .eq(Tag::getUserId, userId);
    tagMapper.delete(deleteWrapper);
    
    log.info("批量删除标签成功：用户ID={}, 标签IDs={}", userId, Arrays.toString(tagIds));
    return true;
}
```

**预期效果**：
- 从N次数据库操作减少到2次（验证+删除）
- 提高批量删除性能

### 3.4 分类统计查询优化

**问题位置**：`StatisticsServiceImpl.getCategoryStatistics()`

**当前实现**：
```java
// 执行了3次独立的COUNT查询
long totalCategories = count(wrapper);
long parentCategories = count(parentWrapper);
long rootCategories = count(rootWrapper);
```

**优化方案**：
合并为一次查询：

```java
// 在 CategoryMapper 中添加方法
@Select("SELECT " +
        "COUNT(*) as totalCategories, " +
        "COUNT(CASE WHEN parent_id IS NOT NULL THEN 1 END) as parentCategories, " +
        "COUNT(CASE WHEN parent_id IS NULL THEN 1 END) as rootCategories " +
        "FROM categories " +
        "WHERE user_id = #{userId} AND deleted = 0 " +
        "AND (#{type} IS NULL OR type = #{type})")
Map<String, Object> selectCategoryStatistics(@Param("userId") Long userId, 
                                             @Param("type") String type);
```

**预期效果**：
- 从3次查询减少到1次
- 减少数据库连接开销

---

## 四、数据维护策略

### 4.1 验证码表清理

**问题**：
- `verification_codes` 表会不断积累过期验证码
- 虽然有 `cleanExpiredCodes()` 方法，但需要手动调用

**建议**：
1. 添加定时任务自动清理过期验证码
2. 在验证码查询时异步清理（避免影响查询性能）

```java
@Scheduled(cron = "0 0 2 * * ?") // 每天凌晨2点执行
public void cleanExpiredVerificationCodes() {
    verificationCodeMapper.cleanExpiredCodes();
    log.info("清理过期验证码完成");
}
```

### 4.2 用户活动表归档

**问题**：
- `user_activity` 表会持续增长，可能影响查询性能
- 历史活动数据通常不需要频繁查询

**建议**：
1. 定期归档历史数据（如6个月前的数据）
2. 考虑按时间分区（如果MySQL版本支持）
3. 或者创建归档表存储历史数据

```sql
-- 创建归档表
CREATE TABLE user_activity_archive LIKE user_activity;

-- 定期归档脚本（建议通过定时任务执行）
INSERT INTO user_activity_archive 
SELECT * FROM user_activity 
WHERE activity_time < DATE_SUB(NOW(), INTERVAL 6 MONTH);

DELETE FROM user_activity 
WHERE activity_time < DATE_SUB(NOW(), INTERVAL 6 MONTH);
```

### 4.3 文档版本表优化

**问题**：
- `document_versions` 表会随着文档更新不断增长
- 可能存储大量历史版本数据

**建议**：
1. 限制每个文档的版本数量（如只保留最近10个版本）
2. 定期清理旧版本
3. 或者考虑使用对象存储存储历史版本

---

## 五、其他优化建议

### 5.1 连接池配置优化

**当前配置**：使用默认连接池配置

**建议**：在 `application.properties` 中添加连接池优化配置

```properties
# HikariCP 连接池配置（如果使用HikariCP）
spring.datasource.hikari.maximum-pool-size=20
spring.datasource.hikari.minimum-idle=5
spring.datasource.hikari.connection-timeout=30000
spring.datasource.hikari.idle-timeout=600000
spring.datasource.hikari.max-lifetime=1800000
spring.datasource.hikari.leak-detection-threshold=60000
```

### 5.2 慢查询日志

**建议**：启用MySQL慢查询日志，定期分析慢查询

```sql
-- 启用慢查询日志
SET GLOBAL slow_query_log = 'ON';
SET GLOBAL long_query_time = 1; -- 记录超过1秒的查询
SET GLOBAL slow_query_log_file = '/var/log/mysql/slow-query.log';
```

### 5.3 全文索引优化

**当前状态**：
- `documents` 表有全文索引 `FULLTEXT idx_content (title, content)`
- `ebooks` 表有全文索引 `FULLTEXT idx_ebook_content (title, author, description)`

**建议**：
1. 确保使用 `MATCH() AGAINST()` 进行全文搜索，而不是 `LIKE`
2. 考虑使用Elasticsearch等专业搜索引擎（如果搜索需求复杂）

### 5.4 逻辑删除字段索引

**问题**：
- 所有表都有 `deleted` 字段用于逻辑删除
- MyBatis Plus会自动添加 `deleted = 0` 条件
- 但 `deleted` 字段通常选择性不高，单独索引意义不大

**建议**：
- 将 `deleted` 字段作为联合索引的最后一个字段（如 `idx_user_deleted_created`）
- 这样可以利用索引的最左前缀原则

---

## 六、优化优先级

### 高优先级（立即执行）
1. ✅ 添加 `document_tags` 表的 `idx_tag_id` 索引
2. ✅ 优化 `SearchServiceImpl.getDocumentIdsByTags()` 使用JOIN查询
3. ✅ 添加常用查询组合的联合索引（documents、ebooks、categories）

### 中优先级（近期执行）
4. ⚠️ 优化统计查询使用SQL聚合函数
5. ⚠️ 优化批量删除操作
6. ⚠️ 添加定时任务清理过期验证码

### 低优先级（长期规划）
7. 📋 用户活动表归档策略
8. 📋 文档版本表清理策略
9. 📋 连接池配置优化
10. 📋 启用慢查询日志

---

## 七、执行建议

1. **先在测试环境验证**：所有索引和查询优化都应该先在测试环境验证
2. **监控性能变化**：优化后监控查询性能，确保有实际提升
3. **分批执行**：不要一次性执行所有优化，分批进行，便于回滚
4. **备份数据**：执行索引创建前，建议备份数据库

---

## 八、预期效果

执行上述优化后，预期可以获得：
- **查询性能提升 30-50%**（特别是带标签筛选的搜索）
- **统计查询性能提升 50-70%**（使用SQL聚合函数）
- **数据库连接数减少**（减少查询次数）
- **内存占用降低**（减少不必要的数据传输）

---

## 九、总结

数据库整体设计良好，主要优化点集中在：
1. **索引优化**：添加联合索引提升查询性能
2. **查询优化**：使用JOIN替代子查询，使用SQL聚合函数
3. **维护策略**：定期清理过期数据，归档历史数据

建议按照优先级逐步实施优化，并在每个阶段进行性能测试验证效果。

