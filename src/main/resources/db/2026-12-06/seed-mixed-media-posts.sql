-- ============================================================
-- 2026-12-06 混合比例图片演示帖（id 201~204）
-- 覆盖 16:9 横图 / 4:3 横图 / 1:1 方图 / 3:4 竖图 / 4:5 竖图 / 9:16 长竖图
-- 幂等脚本（INSERT IGNORE），兼容 H2(MySQL模式) 与 MySQL
-- ============================================================

INSERT IGNORE INTO post (
  id, author_id, channel_id, body, likes_count, reposts_count, replies_count, pinned,
  attachment_kind, attachment_track_id, image, images, place, ai_label, comments_disabled, reply_scope, created_at
) VALUES
-- 5 张不同比例混合横滑图：16:9 横 / 3:4 竖 / 1:1 方 / 9:16 长竖 / 4:3 横
(201, 101, 4, '试音棚随手拍了五张不同机位和画幅，横屏全景、竖拍机架和正方形特写混着放一起留档。',
 128, 19, 0, 0, NULL, NULL, '/post-images/mix-wide-16x9.jpg',
 '/post-images/mix-wide-16x9.jpg,/post-images/mix-port-3x4.jpg,/post-images/cover-1.png,/post-images/mix-tall-9x16.jpg,/post-images/mix-land-4x3.jpg',
 '成都 · 玉林地下室', 0, 0, 'anyone', '2026-12-06 16:15:00'),

-- 2 张对比比例横滑图：4:5 竖 / 16:10 横
(202, 102, 5, '昨晚场地灯光和控台双机位对比，竖构图看氛围，横构图看整场走线。',
 94, 12, 0, 0, NULL, NULL, '/post-images/mix-port-4x5.jpg',
 '/post-images/mix-port-4x5.jpg,/post-images/mix-wide-2.jpg',
 '上海 · 莫干山路', 0, 0, 'anyone', '2026-12-06 16:10:00'),

-- 单张 3:4 竖图
(203, 104, 4, '新搭好的桌面跳线架，竖构图刚好能把上下两排旋钮和电平表完整收进去。',
 76, 9, 0, 0, NULL, NULL, '/post-images/mix-port-3x4.jpg',
 '/post-images/mix-port-3x4.jpg',
 '北京 · 798', 0, 0, 'anyone', '2026-12-06 16:05:00'),

-- 单张 16:9 横图
(204, 3, 5, '半夜排练室宽幅视角，双轨鼓机加贝斯直录试听刚落定。',
 112, 15, 0, 0, NULL, NULL, '/post-images/mix-wide-16x9.jpg',
 '/post-images/mix-wide-16x9.jpg',
 '重庆 · 九街', 0, 0, 'anyone', '2026-12-06 16:00:00');

INSERT IGNORE INTO post_tag (post_id, tag) VALUES
(201, '器材'), (201, '现场'),
(202, '演出'), (202, '控台'),
(203, '合成器'),
(204, '排练');
