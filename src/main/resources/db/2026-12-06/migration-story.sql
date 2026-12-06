-- 个人主页日常/精选快拍表（MySQL）
CREATE TABLE IF NOT EXISTS story (
  id         BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  user_id    BIGINT UNSIGNED NOT NULL COMMENT '所属用户 id',
  title      VARCHAR(40)     NOT NULL DEFAULT '日常' COMMENT '合集名称',
  media_url  VARCHAR(500)    NOT NULL COMMENT '图片或视频路径',
  media_kind VARCHAR(16)     NOT NULL DEFAULT 'image' COMMENT 'image / video',
  caption    VARCHAR(280)        NULL COMMENT '配文（可选）',
  created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY idx_story_user_time (user_id, created_at)
) ENGINE=InnoDB COMMENT='个人主页日常动态';
