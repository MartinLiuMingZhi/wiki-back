# Wiki 数据库SQL文件说明

## 📁 文件结构

```
sql/
├── schema.sql              # 数据库表结构定义（必需）
├── data.sql                # 初始数据（可选）
├── optimize_indexes.sql    # 索引优化脚本（推荐）
├── init.sql                # 完整初始化脚本（一键初始化）
└── README.md              # 本说明文件
```

## 📋 文件说明

### 1. schema.sql
**用途**：创建数据库和所有表结构  
**包含**：
- 数据库创建
- 所有表结构定义（users, documents, ebooks, categories, tags等）
- 基础索引
- 外键约束

**执行方式**：
```bash
mysql -u root -p < src/main/resources/sql/schema.sql
```

### 2. data.sql
**用途**：插入初始数据（可选）  
**包含**：
- 默认角色（USER, ADMIN）
- 默认分类和标签
- 测试用户数据

**执行方式**：
```bash
mysql -u root -p wiki < src/main/resources/sql/data.sql
```

**注意**：此文件包含测试数据，生产环境请谨慎使用或修改后再使用。

### 3. optimize_indexes.sql
**用途**：数据库性能优化索引（推荐执行）  
**包含**：
- 11个性能优化索引
- 安全处理已存在的索引
- 自动处理索引冲突

**执行方式**：
```bash
mysql -u root -p wiki < src/main/resources/sql/optimize_indexes.sql
```

**优化内容**：
- `documents` 表：3个联合索引
- `ebooks` 表：3个联合索引
- `categories` 表：2个联合索引
- `user_activity` 表：2个联合索引
- `bookmarks` 表：1个联合索引
- `document_tags` 表：1个关键索引（标签查询优化）
- `verification_codes` 表：1个优化索引

**预期效果**：
- 查询性能提升 30-70%
- 特别是标签筛选和列表查询性能显著提升

### 4. init.sql
**用途**：数据库初始化提示脚本  
**注意**：由于MySQL的SOURCE命令限制，建议分步执行各个SQL文件

## 🚀 快速开始

### 推荐方式：分步执行
```bash
# 1. 创建数据库和表结构
mysql -u root -p < src/main/resources/sql/schema.sql

# 2. （可选）插入初始数据（仅开发/测试环境）
mysql -u root -p wiki < src/main/resources/sql/data.sql

# 3. 执行索引优化（强烈推荐，提升性能30-70%）
mysql -u root -p wiki < src/main/resources/sql/optimize_indexes.sql
```

### 生产环境初始化
```bash
# 1. 创建数据库和表结构
mysql -u root -p < src/main/resources/sql/schema.sql

# 2. 执行索引优化（必须）
mysql -u root -p wiki < src/main/resources/sql/optimize_indexes.sql

# 注意：生产环境不要执行 data.sql（包含测试数据）
```

## ⚠️ 注意事项

### 1. 备份数据库
执行任何SQL脚本前，请先备份数据库：
```bash
mysqldump -u root -p wiki > wiki_backup_$(date +%Y%m%d_%H%M%S).sql
```

### 2. 索引优化
- `optimize_indexes.sql` 可以安全地重复执行
- 如果索引已存在，脚本会自动跳过
- 不会影响现有数据

### 3. 初始数据
- `data.sql` 包含测试数据，生产环境请修改或删除
- 测试用户密码为：`123456`（已加密）

### 4. 权限要求
执行SQL脚本需要以下权限：
- CREATE DATABASE
- CREATE TABLE
- CREATE INDEX
- INSERT, UPDATE, DELETE

## 🔧 常见问题

### Q1: 执行 optimize_indexes.sql 时提示索引已存在？
**A**: 这是正常的，脚本会自动跳过已存在的索引。可以安全地重复执行。

### Q2: 遇到 "Unable to resolve index 'idx_email_type'" 错误？
**A**: 这个错误已被修复。新版本的 `optimize_indexes.sql` 会自动处理这种情况。

### Q3: 如何验证索引是否创建成功？
**A**: 执行以下SQL：
```sql
SHOW INDEX FROM documents;
SHOW INDEX FROM document_tags;  -- 最重要的索引
```

### Q4: 可以只执行部分索引优化吗？
**A**: 可以，但建议执行完整的优化脚本以获得最佳性能。

## 📊 索引优化详情

### 关键索引说明

1. **`document_tags.idx_tag_id`** ⭐⭐⭐
   - 用途：标签筛选查询优化
   - 影响：标签搜索性能提升 30-50%

2. **`documents.idx_user_deleted_updated`** ⭐⭐
   - 用途：用户文档列表查询优化
   - 影响：列表查询性能提升 20-40%

3. **`ebooks.idx_user_deleted_created`** ⭐⭐
   - 用途：用户电子书列表查询优化
   - 影响：列表查询性能提升 20-40%

## 📝 维护建议

1. **定期备份**：建议每天备份数据库
2. **监控性能**：使用 `EXPLAIN` 分析慢查询
3. **索引维护**：定期检查未使用的索引
4. **数据清理**：定期清理过期验证码和活动记录

## 🔗 相关文档

- [数据库优化分析报告](../../DATABASE_OPTIMIZATION_ANALYSIS.md)
- [数据库优化实施总结](../../DATABASE_OPTIMIZATION_IMPLEMENTATION.md)

---

**最后更新**：2025-12-07  
**版本**：v1.0

