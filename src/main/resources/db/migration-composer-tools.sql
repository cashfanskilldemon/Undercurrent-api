-- ============================================================
-- 增量迁移：发帖工具栏（图片/表情/投票/引用/音乐/地点）
-- 目标库：Undercurrent_test
-- 说明：只建表/加列，可重复执行
-- ============================================================

USE Undercurrent_test;

-- 1. 公共表情包库：任何登录用户都可上传，所有人可用
CREATE TABLE IF NOT EXISTS sticker (
  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  uploader_id BIGINT UNSIGNED NOT NULL                COMMENT '上传者 id',
  name        VARCHAR(60)         NULL                COMMENT '表情名称',
  image       VARCHAR(200)    NOT NULL                COMMENT '文件名，对应 /stickers/xxx',
  created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_sticker_uploader (uploader_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='公共表情包库';

-- 2. 投票：一个帖子最多一个投票
CREATE TABLE IF NOT EXISTS post_poll (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  post_id    BIGINT UNSIGNED NOT NULL                COMMENT '帖子 id',
  duration_h INT             NOT NULL DEFAULT 24     COMMENT '持续小时数',
  ends_at    DATETIME        NOT NULL                COMMENT '截止时间',
  created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_poll_post (post_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='帖子投票';

CREATE TABLE IF NOT EXISTS poll_option (
  id      BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  poll_id BIGINT UNSIGNED NOT NULL                COMMENT '投票 id',
  label   VARCHAR(120)    NOT NULL                COMMENT '选项文字',
  sort_order INT          NOT NULL DEFAULT 0      COMMENT '顺序',
  PRIMARY KEY (id),
  KEY idx_option_poll (poll_id, sort_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='投票选项';

CREATE TABLE IF NOT EXISTS poll_vote (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  option_id  BIGINT UNSIGNED NOT NULL                COMMENT '选项 id',
  poll_id    BIGINT UNSIGNED NOT NULL                COMMENT '投票 id',
  user_id    BIGINT UNSIGNED NOT NULL                COMMENT '投票人',
  created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY uk_vote_user_poll (poll_id, user_id),
  KEY idx_vote_option (option_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='投票记录';

-- 3. 帖子扩展：引用帖子 / 音乐 / 地点 / 投票
ALTER TABLE post
  ADD COLUMN quoted_post_id BIGINT UNSIGNED NULL COMMENT '引用的帖子 id' AFTER image,
  ADD COLUMN music_track_id BIGINT UNSIGNED NULL COMMENT '附带音乐 track id' AFTER quoted_post_id,
  ADD COLUMN place          VARCHAR(120)      NULL COMMENT '发帖地点（手动或浏览器定位）' AFTER music_track_id;
