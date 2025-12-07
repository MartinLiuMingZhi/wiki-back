-- ============================================
-- Wiki 数据库完整初始化脚本
-- 包含：数据库创建、表结构、初始数据、索引优化
-- 执行前请确保MySQL用户有足够权限
-- 
-- 注意：此脚本需要在MySQL命令行中执行，不能直接通过mysql命令执行
-- 建议分步执行各个SQL文件
-- ============================================

-- 创建数据库
CREATE DATABASE IF NOT EXISTS wiki CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE wiki;

-- ============================================
-- 初始化完成提示
-- ============================================
SELECT 'Please execute the following files in order:' AS message;
SELECT '1. schema.sql - Create database and tables' AS step1;
SELECT '2. data.sql - Insert initial data (optional)' AS step2;
SELECT '3. optimize_indexes.sql - Create performance indexes' AS step3;

