-- ============================================================
-- 增量迁移：账号（handle）修改记录，30 天内只能修改一次
-- 目标库：Undercurrent_test
-- 说明：只建表，可重复执行
-- ============================================================

USE Undercurrent_test;

CREATE TABLE IF NOT EXISTS user_handle_change (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id    BIGINT UNSIGNED NOT NULL                COMMENT '用户 id',
  changed_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '修改时间',
  PRIMARY KEY (id),
  KEY idx_user_handle_time (user_id, changed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='用户账号修改记录，用于 30 天一次限制';
