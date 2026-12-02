-- ============================================================
-- 2026-12-02 私聊表（为「合作者优先最近聊天的好友」准备）
-- 聊天功能尚未开发，表先建好；合作者候选查询已按
-- 最近聊天 → 我关注的人 → 粉丝数 排序，等聊天上线自动生效。
-- 兼容 MySQL 5.7+ 与 H2
-- 命名约定：不使用 thread（避免与 Threads / 讨论串混淆），会话一律用 conversation
-- ============================================================

CREATE TABLE IF NOT EXISTS chat_conversation (
  id                   BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  user_a_id            BIGINT UNSIGNED NOT NULL COMMENT '较小的 user id',
  user_b_id            BIGINT UNSIGNED NOT NULL COMMENT '较大的 user id',
  last_message_at      DATETIME            NULL COMMENT '最后一条消息时间，NULL 表示还没发过消息',
  last_message_preview VARCHAR(120)        NULL COMMENT '会话列表用的最后一条摘要',
  created_at           DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  CONSTRAINT uk_chat_pair UNIQUE (user_a_id, user_b_id),
  KEY idx_a_time (user_a_id, last_message_at DESC),
  KEY idx_b_time (user_b_id, last_message_at DESC)
) COMMENT='私聊会话（user_a_id < user_b_id，一对用户只有一条）';

CREATE TABLE IF NOT EXISTS chat_message (
  id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
  conversation_id BIGINT UNSIGNED NOT NULL,
  sender_id       BIGINT UNSIGNED NOT NULL,
  body            TEXT            NOT NULL,
  content_type    VARCHAR(16)     NOT NULL DEFAULT 'text' COMMENT 'text / image / post',
  read_at         DATETIME            NULL COMMENT '对方已读时间',
  created_at      DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_conv_time (conversation_id, created_at),
  KEY idx_sender (sender_id)
) COMMENT='私聊消息';
