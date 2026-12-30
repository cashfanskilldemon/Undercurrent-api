package com.undercurrent.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 启动时幂等初始化评分榜相关表：站外歌曲库、评分记录、歌手/歌曲评论与点赞（兼容 MySQL 与 H2） */
@Slf4j
@Component
@RequiredArgsConstructor
public class RatingSchemaInit implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        String[] ddls = {
                """
                CREATE TABLE IF NOT EXISTS rated_song (
                  id           BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                  source       VARCHAR(16)     NOT NULL,
                  external_id  VARCHAR(64)     NOT NULL,
                  title        VARCHAR(200)    NOT NULL,
                  artist_name  VARCHAR(200)    NOT NULL,
                  album_name   VARCHAR(200)        NULL,
                  cover_url    VARCHAR(500)        NULL,
                  duration_sec INT UNSIGNED    NOT NULL DEFAULT 0,
                  external_url VARCHAR(500)        NULL,
                  preview_url  VARCHAR(500)        NULL,
                  created_by   BIGINT UNSIGNED     NULL,
                  created_at   DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (id),
                  UNIQUE KEY uk_rated_song_ext (source, external_id),
                  KEY idx_rated_song_title (title)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS rating_vote (
                  target_type VARCHAR(16)     NOT NULL,
                  target_id   BIGINT UNSIGNED NOT NULL,
                  user_id     BIGINT UNSIGNED NOT NULL,
                  score       INT             NOT NULL,
                  created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  updated_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (target_type, target_id, user_id),
                  KEY idx_rating_target (target_type, target_id)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS rating_comment (
                  id          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
                  target_type VARCHAR(16)     NOT NULL,
                  target_id   BIGINT UNSIGNED NOT NULL,
                  user_id     BIGINT UNSIGNED NOT NULL,
                  parent_id   BIGINT UNSIGNED     NULL,
                  body        VARCHAR(500)    NOT NULL,
                  likes_count INT UNSIGNED    NOT NULL DEFAULT 0,
                  created_at  DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (id),
                  KEY idx_rc_target (target_type, target_id, created_at)
                )
                """,
                """
                CREATE TABLE IF NOT EXISTS rating_comment_reaction (
                  user_id    BIGINT UNSIGNED NOT NULL,
                  comment_id BIGINT UNSIGNED NOT NULL,
                  created_at DATETIME        NOT NULL DEFAULT CURRENT_TIMESTAMP,
                  PRIMARY KEY (user_id, comment_id),
                  KEY idx_rcr_comment (comment_id)
                )
                """
        };
        for (String ddl : ddls) {
            try {
                jdbcTemplate.execute(ddl);
            } catch (Exception e) {
                log.warn("初始化评分相关表失败：{}", e.getMessage());
            }
        }
    }
}
