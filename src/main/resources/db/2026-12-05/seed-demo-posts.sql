-- ============================================================
-- 2026-12-05 演示假数据：为假用户配头像 + 新增 10 位假用户 + 30 条帖子（多图 4-9 张）
-- 幂等脚本（INSERT IGNORE + WHERE avatar IS NULL），兼容 H2(MySQL模式) 与 MySQL
-- ============================================================

-- 1. 给已有种子用户（1~10）补齐头像
UPDATE app_user SET avatar = '/artists/100529.jpg'  WHERE id = 1  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/100698.jpg'  WHERE id = 2  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/100850.jpg'  WHERE id = 3  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/102015.jpg'  WHERE id = 4  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/102057.jpg'  WHERE id = 5  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/102714.jpg'  WHERE id = 6  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/102717.jpg'  WHERE id = 7  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/102939.jpg'  WHERE id = 8  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/103817.jpg'  WHERE id = 9  AND avatar IS NULL;
UPDATE app_user SET avatar = '/artists/104457.jpg'  WHERE id = 10 AND avatar IS NULL;

-- 2. 新增 10 位地下音乐假用户（均配头像与完整资料，可点击进主页）
INSERT IGNORE INTO app_user (id, handle, nickname, avatar_hue, avatar, city, role, bio, followers_count, following_count, verified, status, created_at) VALUES
(101, 'sub_alley',    '暗巷Sub',      18,  '/artists/105770.jpg',  '成都', '制作人',   '808 / Memphis / 深夜地下室采样切片',           14280, 63, 1, 1, '2026-11-28 21:00:00'),
(102, 'kuro_tape',    '黑胶Kuro',     210, '/artists/105866.jpg',  '上海', 'DJ',       'Vinyl only · UK Garage / Jungle / Dubstep',     22640, 89, 1, 1, '2026-11-28 22:15:00'),
(103, 'moss_808',     '苔藓808',      142, '/artists/106329.jpg',  '杭州', '音乐人',   '写词做 beat，偶尔在西湖边演出',                  6830, 41, 0, 1, '2026-11-29 14:20:00'),
(104, 'static_bloom', '噪点花',       310, '/artists/1086078.jpg', '北京', '制作人',   '模块化合成器 / 磁带延迟 / Ambient Techno',       11590, 52, 1, 1, '2026-11-29 19:05:00'),
(105, 'neon_fog',     '霓虹雾',       265, '/artists/11074.jpg',   '重庆', '音乐人',   'Foggy city trap & experimental bass',            8940, 74, 0, 1, '2026-11-30 11:30:00'),
(106, 'crate_digger', '挖碟老张',     48,  '/artists/11107.jpg',   '广州', '乐评人',   '专挖 70-90 年代冷门爵士灵魂黑胶',               15320, 118, 1, 1, '2026-11-30 16:40:00'),
(107, 'raw_transient','瞬态工坊',     192, '/artists/11234.jpg',   '深圳', '录音师',   '独立混音母带，喜欢留一点磁带底噪',               7420, 39, 0, 1, '2026-12-01 09:10:00'),
(108, 'echo_909',     '回声909',      340, '/artists/11238.jpg',   '武汉', 'DJ',       'Acid House / Electro / 凌晨三点舞池',           10450, 84, 1, 1, '2026-12-01 23:50:00'),
(109, 'rust_coil',    '生锈线圈',     90,  '/artists/11257.jpg',   '西安', '插件作者', '手焊弹簧混响与失真效果器',                       4910, 27, 0, 1, '2026-12-02 15:00:00'),
(110, 'late_metro',   '末班车MC',     15,  '/artists/11514.jpg',   '南京', '音乐人',   'Boom Bap 叙事说唱 · 不玩虚的',                  16870, 55, 1, 1, '2026-12-03 18:20:00');

-- 3. 新增 30 条假数据帖子（id 101~130，含 18 条 4~9 张多图帖）
INSERT IGNORE INTO post (
  id, author_id, channel_id, body, likes_count, reposts_count, replies_count, pinned,
  attachment_kind, attachment_track_id, image, images, place, ai_label, comments_disabled, reply_scope, created_at
) VALUES
-- 4 张图
(101, 101, 4, '整理了一晚上的桌面鼓机与采样工作台，SP-404 配老磁带机质感太绝了，拍了 4 张细节图留个档。',
 184, 29, 2, 0, NULL, NULL, '/post-images/cover-1.png',
 '/post-images/cover-1.png,/artists/11614.jpg,/artists/11688.jpg,/artists/11759.jpg',
 '成都 · 玉林地下室', 0, 0, 'anyone', '2026-12-05 13:40:00'),

-- 6 张图
(102, 102, 5, '昨晚上海仓库派对现场抓拍 6 连发，后半场直接切进 140 BPM UKG 和 Jungle，全场汗水拉满。',
 412, 64, 2, 0, NULL, NULL, '/artists/1006039.jpg',
 '/artists/1006039.jpg,/artists/1016169.jpg,/artists/1019466.jpg,/artists/1021040.jpg,/post-images/cover-2.png,/artists/1023337.jpg',
 '上海 · 莫干山路', 0, 0, 'anyone', '2026-12-05 13:15:00'),

-- 5 张图
(103, 104, 4, '新搭好的 6U 模块化合成器机架，5 张不同跳线组合实拍，主要做颗粒纹理和低频脉冲。',
 238, 37, 1, 0, NULL, NULL, '/post-images/cover-3.png',
 '/post-images/cover-3.png,/artists/1032146.jpg,/artists/1032300.jpg,/artists/1037023.jpg,/artists/1039647.jpg',
 '北京 · 798', 0, 0, 'anyone', '2026-12-05 12:50:00'),

-- 8 张图
(104, 106, 3, '周末在二手市场一箱黑胶里淘出的 8 张冷门唱片封面，里面好几段灵魂乐前奏可以直接拿来切片！',
 529, 91, 2, 0, NULL, NULL, '/artists/1043290.jpg',
 '/artists/1043290.jpg,/artists/1044268.jpg,/artists/1050316.jpg,/artists/1050317.jpg,/artists/1058218.jpg,/post-images/cover-4.png,/artists/1075048.jpg,/artists/1081839.jpg',
 '广州 · 东山口', 0, 0, 'anyone', '2026-12-05 12:10:00'),

-- 9 张图
(105, 110, 1, '新专辑视觉和巡演九城海报先放出来 9 张，封面全胶片实拍，下周先放第一首主打《末班站台》。',
 673, 148, 2, 0, NULL, NULL, '/post-images/cover-5.png',
 '/post-images/cover-5.png,/artists/1085047.jpg,/artists/1120009.jpg,/artists/1124282.jpg,/artists/1132066.jpg,/artists/1132243.jpg,/artists/1137239.jpg,/artists/1148055.jpg,/post-images/cover-6.png',
 '南京 · 新街口', 0, 0, 'anyone', '2026-12-05 11:35:00'),

-- 7 张图
(106, 103, 1, '西湖边露天 cypher 到深夜的 7 张瞬间，吉他 loop 配 808 鼓机原来这么搭。',
 195, 22, 1, 0, NULL, NULL, '/artists/1155029.jpg',
 '/artists/1155029.jpg,/artists/1170012.jpg,/artists/1178170.jpg,/artists/1180145.jpg,/post-images/cover-1.png,/artists/100529.jpg,/artists/100698.jpg',
 '杭州 · 西湖', 0, 0, 'anyone', '2026-12-05 11:00:00'),

-- 纯文字 + track
(107, 1, 1, '把上个月录的 4 首未发行小样重新用磁带过了一遍，底噪保留在 -58dB 左右，听感比纯数字干冷好太多。',
 162, 19, 1, 0, 'track', 1, NULL, NULL, NULL, 0, 0, 'anyone', '2026-12-05 10:25:00'),

-- 5 张图
(108, 107, 2, '最近工作室新收的几台老式压限器与均衡器（5 张面板特写），拿来过总线 808 瞬间变厚。',
 274, 41, 1, 0, NULL, NULL, '/artists/100850.jpg',
 '/artists/100850.jpg,/artists/102015.jpg,/artists/102057.jpg,/artists/102714.jpg,/post-images/cover-2.png',
 '深圳 · 蛇口', 0, 0, 'anyone', '2026-12-05 09:45:00'),

-- 4 张图
(109, 108, 5, '武汉凌晨三点 Acid House 专场返图 4 张，303 滤波扫起来的时候整个场子都在震。',
 310, 48, 0, 0, NULL, NULL, '/artists/102717.jpg',
 '/artists/102717.jpg,/artists/102939.jpg,/artists/103817.jpg,/artists/104457.jpg',
 '武汉 · 光谷', 0, 0, 'anyone', '2026-12-05 09:10:00'),

-- 6 张图 + AI 标签示例
(110, 105, 6, '用 AI 辅助生成了几版实验电子舞台视觉概念图（6 张），再手动加了一层 CRT 扫描线做底。',
 149, 16, 0, 0, NULL, NULL, '/post-images/cover-6.png',
 '/post-images/cover-6.png,/artists/105770.jpg,/artists/105866.jpg,/artists/106329.jpg,/artists/1086078.jpg,/artists/11074.jpg',
 '重庆 · 九街', 1, 0, 'anyone', '2026-12-05 08:30:00'),

-- 纯文字
(111, 2, 2, '做 UK Bass 的兄弟千万别在 40Hz 以下切太狠，留一点超低频谐波在小音箱上反而更有存在感。',
 208, 35, 1, 0, NULL, NULL, NULL, NULL, NULL, 0, 0, 'anyone', '2026-12-04 23:20:00'),

-- 7 张图
(112, 109, 4, '周末自己焊了一台弹簧混响盒，拍了 7 张电路板与外壳喷漆过程，敲一下弹簧声音太迷幻了。',
 356, 73, 1, 0, NULL, NULL, '/artists/11107.jpg',
 '/artists/11107.jpg,/artists/11234.jpg,/artists/11238.jpg,/artists/11257.jpg,/artists/11514.jpg,/post-images/cover-3.png,/artists/11614.jpg',
 '西安 · 老城根', 0, 0, 'anyone', '2026-12-04 22:10:00'),

-- 4 张图
(113, 3, 3, '昨天把一套 70 年代日本放克黑胶全转录成了 24bit/96kHz 工程，4 张内页折页太有年代感。',
 144, 18, 0, 0, NULL, NULL, '/artists/11688.jpg',
 '/artists/11688.jpg,/artists/11759.jpg,/artists/1006039.jpg,/post-images/cover-4.png',
 '重庆 · 较场口', 0, 0, 'anyone', '2026-12-04 21:05:00'),

-- 纯文字 + track
(114, 4, 1, '翻出一盘三年前录坏的卡带，居然正好卡在 82 BPM，顺手切了一段 lo-fi boom bap。',
 118, 12, 0, 0, 'track', 6, NULL, NULL, NULL, 0, 0, 'anyone', '2026-12-04 20:15:00'),

-- 8 张图
(115, 101, 1, '最近在做的一张纯器乐 Beat Tape 封面和分轨图预览（8 张），每首都不超过 2 分钟，全是碎拍。',
 287, 54, 1, 0, NULL, NULL, '/post-images/cover-1.png',
 '/post-images/cover-1.png,/post-images/cover-2.png,/artists/1016169.jpg,/artists/1019466.jpg,/artists/1021040.jpg,/artists/1023337.jpg,/artists/1032146.jpg,/post-images/cover-5.png',
 NULL, 0, 0, 'anyone', '2026-12-04 19:30:00'),

-- 5 张图
(116, 102, 5, '本周五上海地下室双舞台时间表 + 5 位参演 DJ 定妆照，早场 22:00 开始。',
 229, 46, 0, 0, NULL, NULL, '/artists/1032300.jpg',
 '/artists/1032300.jpg,/artists/1037023.jpg,/artists/1039647.jpg,/artists/1043290.jpg,/artists/1044268.jpg',
 '上海 · 静安', 0, 0, 'anyone', '2026-12-04 18:20:00'),

-- 纯文字
(117, 7, 4, 'Soot 插件刚补了一个低频动态跟随旋钮，对 808 和底鼓打架特别管用，写完测试就发插件区。',
 263, 39, 1, 0, 'plugin', NULL, NULL, NULL, NULL, 0, 0, 'anyone', '2026-12-04 17:10:00'),

-- 9 张图
(118, 106, 6, '深圳唱片市集全天逛下来淘了 9 张品相完好的首版黑胶，回家逐张清洗试听。',
 391, 61, 1, 0, NULL, NULL, '/artists/1050316.jpg',
 '/artists/1050316.jpg,/artists/1050317.jpg,/artists/1058218.jpg,/artists/1075048.jpg,/artists/1081839.jpg,/artists/1085047.jpg,/artists/1120009.jpg,/artists/1124282.jpg,/post-images/cover-6.png',
 '深圳 · 华侨城', 0, 0, 'anyone', '2026-12-04 16:00:00'),

-- 纯文字
(119, 5, 2, '请问大家人声齿音是用动态 EQ 还是专门的 De-esser？我发现动态 EQ 在 6k~8k 听感更自然。',
 94, 8, 2, 0, NULL, NULL, NULL, NULL, NULL, 0, 0, 'anyone', '2026-12-04 15:10:00'),

-- 4 张图
(120, 6, 5, '杭州下周现场场地音响调试现场 4 张，两只超低音箱直接贴墙摆，低频冲击力够猛。',
 176, 21, 0, 0, NULL, NULL, '/artists/1132066.jpg',
 '/artists/1132066.jpg,/artists/1132243.jpg,/artists/1137239.jpg,/post-images/cover-2.png',
 '杭州 · 下沙', 0, 0, 'anyone', '2026-12-04 14:25:00'),

-- 6 张图
(121, 104, 1, '深夜闭灯做了一段 118 BPM Deep House，6 张合成器亮灯的氛围图配这段律动刚刚好。',
 245, 31, 0, 0, 'track', 2, '/post-images/cover-3.png',
 '/post-images/cover-3.png,/artists/1148055.jpg,/artists/1155029.jpg,/artists/1170012.jpg,/artists/1178170.jpg,/artists/1180145.jpg',
 NULL, 0, 0, 'anyone', '2026-12-04 13:10:00'),

-- 纯文字
(122, 8, 4, '收了一台成色很好的二手 Roland TR-8S，现场串场比纯电脑稳太多了。',
 132, 14, 0, 0, NULL, NULL, NULL, NULL, NULL, 0, 0, 'anyone', '2026-12-04 12:00:00'),

-- 5 张图
(123, 110, 6, '排练室熬夜写完八个八拍，窗外天都亮了，随手拍了 5 张街角早晨。',
 198, 25, 0, 0, NULL, NULL, '/artists/100529.jpg',
 '/artists/100529.jpg,/artists/100698.jpg,/artists/100850.jpg,/artists/102015.jpg,/post-images/cover-4.png',
 '南京 · 颐和路', 0, 0, 'anyone', '2026-12-04 10:40:00'),

-- 7 张图
(124, 103, 1, '给本地滑板纪录片配的 7 段原声采样分轨与拍摄花絮照，全是街道环境音切出来的节奏。',
 315, 52, 1, 0, NULL, NULL, '/post-images/cover-5.png',
 '/post-images/cover-5.png,/artists/102057.jpg,/artists/102714.jpg,/artists/102717.jpg,/artists/102939.jpg,/artists/103817.jpg,/artists/104457.jpg',
 '杭州 · 滨江', 0, 0, 'anyone', '2026-12-04 09:30:00'),

-- 纯文字
(125, 107, 2, '母带响度别盲目追 -6 LUFS，流媒体平台会自动压回去，-9 到 -10 LUFS 动态空间反而最耐听。',
 284, 67, 1, 0, NULL, NULL, NULL, NULL, NULL, 0, 0, 'anyone', '2026-12-04 08:20:00'),

-- 4 张图
(126, 105, 1, '重庆轻轨穿楼下面的采样录了半小时，配上 140 BPM Grime 鼓组居然很契合（4 张现场图）。',
 219, 34, 0, 0, 'track', 4, '/artists/105770.jpg',
 '/artists/105770.jpg,/artists/105866.jpg,/artists/106329.jpg,/post-images/cover-1.png',
 '重庆 · 李子坝', 0, 0, 'anyone', '2026-12-03 23:15:00'),

-- 8 张图
(127, 108, 5, '武汉独立厂牌联名周边与黑胶试听会 8 张返图，到场的制作人比预期多了一倍。',
 342, 49, 0, 0, NULL, NULL, '/artists/1086078.jpg',
 '/artists/1086078.jpg,/artists/11074.jpg,/artists/11107.jpg,/artists/11234.jpg,/artists/11238.jpg,/artists/11257.jpg,/artists/11514.jpg,/post-images/cover-6.png',
 '武汉 · 汉口', 0, 0, 'anyone', '2026-12-03 21:40:00'),

-- 纯文字
(128, 109, 4, '有人试过把吉他失真单块串联到鼓机总线后面吗？轻微过载能让军鼓瞬间立起来。',
 151, 17, 1, 0, NULL, NULL, NULL, NULL, NULL, 0, 0, 'anyone', '2026-12-03 20:10:00'),

-- 5 张图
(129, 101, 3, '整理了 5 张自己最常用的老磁带机与麦克风型号图，预算有限的话先搞一只好动圈就够了。',
 276, 44, 0, 0, NULL, NULL, '/post-images/cover-2.png',
 '/post-images/cover-2.png,/artists/11614.jpg,/artists/11688.jpg,/artists/11759.jpg,/artists/1006039.jpg',
 NULL, 0, 0, 'anyone', '2026-12-03 19:00:00'),

-- 6 张图
(130, 102, 1, '今年最喜欢的一组地下电子封面设计合集（6 张），极简黑白排版越看越耐看。',
 309, 58, 0, 0, 'track', 8, '/post-images/cover-3.png',
 '/post-images/cover-3.png,/post-images/cover-4.png,/post-images/cover-5.png,/artists/1016169.jpg,/artists/1019466.jpg,/artists/1021040.jpg',
 NULL, 0, 0, 'anyone', '2026-12-03 17:30:00');

-- 4. 补齐部分新帖标签与回复
INSERT IGNORE INTO post_tag (post_id, tag) VALUES
(101, '器材'), (101, 'SP-404'),
(102, '演出'), (102, 'UKG'),
(103, '合成器'), (103, '器材'),
(104, '采样'), (104, '黑胶'),
(105, 'boombap'), (105, '演出'),
(108, '母带'), (108, '808'),
(110, 'AI视觉'),
(111, '母带'), (111, '808'),
(112, 'DIY'), (112, '器材'),
(117, '插件更新'),
(125, '母带'), (125, 'LUFS');

INSERT IGNORE INTO post_reply (id, post_id, author_id, parent_id, body, likes_count, created_at) VALUES
(101, 101, 2,   NULL, 'SP-404 过完磁带机那个高频滚降确实舒服。', 14, '2026-12-05 13:45:00'),
(102, 101, 107, NULL, '底噪控制得真干净。', 7, '2026-12-05 13:50:00'),
(103, 102, 108, NULL, '昨晚后半场 Jungle 切得太炸了！', 22, '2026-12-05 13:22:00'),
(104, 102, 103, NULL, '求歌单，最后那首 breakbeat 是谁的？', 9, '2026-12-05 13:30:00'),
(105, 104, 1,   NULL, '第三张那张爵士鼓段我可以听一整天。', 19, '2026-12-05 12:30:00'),
(106, 105, 101, NULL, '成都站留两张前排！', 31, '2026-12-05 11:45:00'),
(107, 111, 107, NULL, '同意，-10 LUFS 保瞬态比硬顶 -6 好听太多。', 16, '2026-12-04 23:35:00'),
(108, 119, 107, NULL, '我一般动态 EQ 先压 7k，再用温和一点的 de-esser 收尾。', 11, '2026-12-04 15:28:00');
