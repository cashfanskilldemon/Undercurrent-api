package com.undercurrent.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 启动时幂等初始化设置、活跃会话与私密账号关注申请表（兼容 MySQL 5.7/8.0 与 H2） */
@Slf4j
@Component
@RequiredArgsConstructor
public class SettingsSchemaInit implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        String[] ddls = {
                """
                CREATE TABLE IF NOT EXISTS user_settings (
                  user_id       BIGINT UNSIGNED NOT NULL,
                  settings_json TEXT            NOT NULL,
                  updated_at    DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (user_id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS user_session (
                  id             BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                  user_id        BIGINT UNSIGNED NOT NULL,
                  token_id       VARCHAR(64)     NOT NULL,
                  browser        VARCHAR(64)     NOT NULL DEFAULT 'Web 浏览器',
                  os             VARCHAR(64)     NOT NULL DEFAULT '未知系统',
                  ip             VARCHAR(64)         NULL,
                  last_active_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  revoked        TINYINT(1)      NOT NULL DEFAULT 0,
                  created_at     DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (id),
                  UNIQUE KEY uk_session_token (token_id),
                  KEY idx_session_user (user_id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS follow_request (
                  requester_id BIGINT UNSIGNED NOT NULL,
                  target_id    BIGINT UNSIGNED NOT NULL,
                  created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (requester_id, target_id),
                  KEY idx_fr_target (target_id)
                )
                """
        };
        for (String ddl : ddls) {
            try {
                jdbcTemplate.execute(ddl);
            } catch (Exception e) {
                log.warn("初始化设置相关表失败（可手工执行 schema.sql）：{}", e.getMessage());
            }
        }
    }
}
