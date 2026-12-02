-- ============================================================
-- 2026-12-02 发帖设置（发布栏）
-- 可见范围 / 合作者 / AI 标识 / 定时发布 / 隐藏获赞数 / 关闭评论 / 分享开关 / 替代文本
-- 兼容 MySQL 5.7+ 与 H2（H2 本地库已建表时执行本脚本补列即可）
-- ============================================================

ALTER TABLE post ADD COLUMN visibility VARCHAR(16) NOT NULL DEFAULT 'public';
ALTER TABLE post ADD COLUMN collaborators TEXT NULL;
ALTER TABLE post ADD COLUMN hidden_from TEXT NULL;
ALTER TABLE post ADD COLUMN ai_label TINYINT NOT NULL DEFAULT 0;
ALTER TABLE post ADD COLUMN scheduled_at DATETIME NULL;
ALTER TABLE post ADD COLUMN hide_counts TINYINT NOT NULL DEFAULT 0;
ALTER TABLE post ADD COLUMN comments_disabled TINYINT NOT NULL DEFAULT 0;
ALTER TABLE post ADD COLUMN share_threads TINYINT NOT NULL DEFAULT 1;
ALTER TABLE post ADD COLUMN auto_threads TINYINT NOT NULL DEFAULT 0;
ALTER TABLE post ADD COLUMN alt_text TEXT NULL;
