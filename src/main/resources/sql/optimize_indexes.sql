-- ============================================
-- 数据库索引优化脚本
-- 执行前请备份数据库！
-- 此脚本会安全处理可能已存在的索引
-- ============================================

USE wiki;

-- ============================================
-- 辅助函数：安全创建索引（如果不存在）
-- ============================================
DELIMITER $$

DROP PROCEDURE IF EXISTS create_index_if_not_exists$$
CREATE PROCEDURE create_index_if_not_exists(
    IN p_table_name VARCHAR(64),
    IN p_index_name VARCHAR(64),
    IN p_index_columns VARCHAR(255)
)
BEGIN
    DECLARE index_exists INT DEFAULT 0;
    
    SELECT COUNT(*) INTO index_exists
    FROM INFORMATION_SCHEMA.STATISTICS
    WHERE table_schema = DATABASE()
    AND table_name = p_table_name
    AND index_name = p_index_name;
    
    IF index_exists = 0 THEN
        SET @sql = CONCAT('ALTER TABLE ', p_table_name, ' ADD INDEX ', p_index_name, ' (', p_index_columns, ')');
        PREPARE stmt FROM @sql;
        EXECUTE stmt;
        DEALLOCATE PREPARE stmt;
    END IF;
END$$

DELIMITER ;

-- ============================================
-- 1. documents 表索引优化
-- ============================================

CALL create_index_if_not_exists('documents', 'idx_user_deleted_updated', 'user_id, deleted, updated_at');
CALL create_index_if_not_exists('documents', 'idx_user_deleted_created', 'user_id, deleted, created_at');
CALL create_index_if_not_exists('documents', 'idx_user_category_deleted', 'user_id, category_id, deleted');

-- ============================================
-- 2. ebooks 表索引优化
-- ============================================

CALL create_index_if_not_exists('ebooks', 'idx_user_deleted_created', 'user_id, deleted, created_at');
CALL create_index_if_not_exists('ebooks', 'idx_user_category_deleted', 'user_id, category_id, deleted');
CALL create_index_if_not_exists('ebooks', 'idx_user_favorite', 'user_id, is_favorite, deleted');

-- ============================================
-- 3. categories 表索引优化
-- ============================================

CALL create_index_if_not_exists('categories', 'idx_user_type_deleted', 'user_id, type, deleted');
CALL create_index_if_not_exists('categories', 'idx_user_parent_type', 'user_id, parent_id, type, deleted');

-- ============================================
-- 4. user_activity 表索引优化
-- ============================================

CALL create_index_if_not_exists('user_activity', 'idx_user_time', 'user_id, activity_time');
CALL create_index_if_not_exists('user_activity', 'idx_user_type_time', 'user_id, activity_type, activity_time');

-- ============================================
-- 5. bookmarks 表索引优化
-- ============================================

CALL create_index_if_not_exists('bookmarks', 'idx_user_deleted_created', 'user_id, deleted, created_at');

-- ============================================
-- 6. document_tags 表索引优化（重要！）
-- ============================================

CALL create_index_if_not_exists('document_tags', 'idx_tag_id', 'tag_id');

-- ============================================
-- 7. verification_codes 表索引优化
-- ============================================

-- 安全删除旧索引（如果存在）
SET @dbname = DATABASE();
SET @tablename = 'verification_codes';
SET @indexname = 'idx_email_type';
SET @preparedStatement = (SELECT IF(
    (
        SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
        WHERE table_schema = @dbname
        AND table_name = @tablename
        AND index_name = @indexname
    ) > 0,
    CONCAT('DROP INDEX ', @indexname, ' ON ', @tablename),
    'SELECT "Index idx_email_type does not exist, skipping drop" AS message'
));
PREPARE stmt FROM @preparedStatement;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 创建优化后的索引（如果已存在则跳过）
SET @preparedStatement = (SELECT IF(
    (
        SELECT COUNT(*) FROM INFORMATION_SCHEMA.STATISTICS
        WHERE table_schema = @dbname
        AND table_name = @tablename
        AND index_name = 'idx_email_type_used_expire'
    ) > 0,
    'SELECT "Index idx_email_type_used_expire already exists, skipping create" AS message',
    'ALTER TABLE verification_codes ADD INDEX idx_email_type_used_expire (email, type, used, expire_time)'
));
PREPARE stmt FROM @preparedStatement;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- ============================================
-- 清理辅助存储过程
-- ============================================
DROP PROCEDURE IF EXISTS create_index_if_not_exists;

-- ============================================
-- 索引创建完成
-- ============================================

-- 查看所有索引（可选，用于验证）
-- SHOW INDEX FROM documents;
-- SHOW INDEX FROM ebooks;
-- SHOW INDEX FROM categories;
-- SHOW INDEX FROM user_activity;
-- SHOW INDEX FROM bookmarks;
-- SHOW INDEX FROM document_tags;
-- SHOW INDEX FROM verification_codes;
