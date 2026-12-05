-- 2026-12-05 帖子选项：谁能回复和引用（anyone / followers / following / mentioned）
ALTER TABLE `post` ADD COLUMN `reply_scope` VARCHAR(20) NOT NULL DEFAULT 'anyone' AFTER `comments_disabled`;
