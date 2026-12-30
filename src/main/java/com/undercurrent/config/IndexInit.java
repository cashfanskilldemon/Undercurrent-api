package com.undercurrent.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** 启动时幂等补齐高频查询复合索引，兼容 MySQL 与 H2（已存在则静默跳过） */
@Slf4j
@Component
@RequiredArgsConstructor
public class IndexInit implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        String[] ddls = {
                "CREATE INDEX idx_user_session_online ON user_session (user_id, revoked, last_active_at)",
                "CREATE INDEX idx_dm_conv_unread ON direct_message (conversation_id, is_read, sender_id)",
                "CREATE INDEX idx_notif_rec_time ON notification (recipient_id, created_at DESC, id DESC)",
                "CREATE INDEX idx_notif_dedup ON notification (recipient_id, type, href, is_read)",
                "CREATE INDEX idx_rv_user_recent ON rating_vote (target_type, user_id, updated_at DESC)",
                "CREATE INDEX idx_rc_target_hot ON rating_comment (target_type, target_id, likes_count DESC, id DESC)",
                "CREATE INDEX idx_rc_parent ON rating_comment (parent_id)",
                "CREATE INDEX idx_post_entry_pin_time ON post (entry_type, is_pinned DESC, created_at DESC)",
                "CREATE INDEX idx_story_created ON story (created_at DESC)",
                "CREATE INDEX idx_tcr_comment_kind ON track_comment_reaction (comment_id, kind)",
                "CREATE INDEX idx_dm_track ON direct_message (track_id)",
                "CREATE INDEX idx_dm_post ON direct_message (post_id)"
        };
        for (String ddl : ddls) {
            try {
                jdbcTemplate.execute(ddl);
            } catch (Exception e) {
                String msg = String.valueOf(e.getMessage()).toLowerCase();
                if (!msg.contains("duplicate") && !msg.contains("already exists")) {
                    log.debug("跳过索引初始化（{}）：{}", ddl, e.getMessage());
                }
            }
        }
    }
}
