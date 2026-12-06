-- 个人主页日常演示数据（幂等插入）
INSERT IGNORE INTO story (id, user_id, title, media_url, media_kind, caption, created_at) VALUES
(1, 12, '日常', '/post-images/cover-1.png', 'image', '凌晨两点棚里试了一遍新鼓组，低频拉齐了。', DATEADD('HOUR', -5, CURRENT_TIMESTAMP())),
(2, 12, '日常', '/post-images/cover-3.png', 'image', '准备把这版母带切进下周的现场 Set。', DATEADD('HOUR', -2, CURRENT_TIMESTAMP())),
(3, 1, '日常', '/post-images/cover-2.png', 'image', '80 年代老磁带切出来的底鼓质感。', DATEADD('HOUR', -8, CURRENT_TIMESTAMP())),
(4, 1, '日常', '/post-images/cover-4.png', 'image', '《地铁末班》混音工程截屏留档。', DATEADD('HOUR', -4, CURRENT_TIMESTAMP())),
(5, 101, '日常', '/post-images/cover-5.png', 'image', 'SP-404 桌面采样台夜班中。', DATEADD('HOUR', -6, CURRENT_TIMESTAMP())),
(6, 101, '日常', '/post-images/cover-6.png', 'image', '地下通道采了点环境混响素材。', DATEADD('HOUR', -1, CURRENT_TIMESTAMP())),
(7, 102, '日常', '/artists/105866.jpg', 'image', '今天在唱片行翻到两张绝版 Dubplate。', DATEADD('HOUR', -3, CURRENT_TIMESTAMP())),
(8, 3, '日常', '/post-images/cover-2.png', 'image', '重庆防空洞排练结束。', DATEADD('HOUR', -7, CURRENT_TIMESTAMP())),
(9, 6, '日常', '/post-images/cover-5.png', 'image', '杭州周六地下室设备试音中。', DATEADD('HOUR', -4, CURRENT_TIMESTAMP()));
