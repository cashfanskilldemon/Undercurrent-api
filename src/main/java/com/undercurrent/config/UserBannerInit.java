package com.undercurrent.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 启动时幂等补齐 app_user.banner 列（主页背景图路径），兼容 MySQL 与 H2 */
@Slf4j
@Component
@RequiredArgsConstructor
public class UserBannerInit implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        try {
            jdbcTemplate.execute("ALTER TABLE app_user ADD COLUMN banner VARCHAR(200) NULL");
            log.info("已补齐 app_user.banner 列");
        } catch (Exception e) {
            String msg = String.valueOf(e.getMessage()).toLowerCase();
            if (!msg.contains("duplicate") && !msg.contains("already exists")) {
                log.warn("初始化 app_user.banner 失败：{}", e.getMessage());
            }
        }
    }
}
