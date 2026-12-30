package com.undercurrent.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 启动时幂等补齐 post.entry_type 列（home 主页动态 / discussion 讨论话题），兼容 MySQL 与 H2 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PostEntryTypeInit implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute(
                    "ALTER TABLE post ADD COLUMN entry_type VARCHAR(16) NOT NULL DEFAULT 'home'"
            );
            jdbcTemplate.update(
                    "UPDATE post SET entry_type = 'discussion' WHERE channel_id IN (1, 2, 3, 4)"
            );
            log.info("已补齐 post.entry_type 列并初始化历史讨论数据");
        } catch (Exception e) {
            // 已存在该列时忽略（MySQL Duplicate column / H2 Duplicate column）
            String msg = String.valueOf(e.getMessage()).toLowerCase();
            if (!msg.contains("duplicate") && !msg.contains("already exists")) {
                log.warn("初始化 post.entry_type 失败：{}", e.getMessage());
            }
        }
    }
}
