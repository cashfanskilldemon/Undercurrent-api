-- ============================================================
-- 2026-12-22 同步 Undercurrent_test 至本地 H2 库
-- 覆盖：英文昵称更新、种子用户 22~39 (+ 会话引用账号 17 无敏感字段)、
--       插件 101~128、作品 1~18 (含 audio_path/cover/lyrics)、
--       时间轴评论 track_comment (112 条)、私信会话与演示消息 (1~14)
-- 幂等脚本（INSERT IGNORE / UPDATE），兼容 H2(MySQL模式) 与 MySQL
-- 注：uploads/ 下音频与封面为本地未入库文件，不影响启动与接口查询
-- ============================================================

-- 1. 同步种子用户英文昵称（1~10, 101~110）
UPDATE app_user SET nickname = 'ghostwire' WHERE id = 1 AND handle = 'ghostwire';
UPDATE app_user SET nickname = 'LINE 9' WHERE id = 2 AND handle = 'line9';
UPDATE app_user SET nickname = 'ASHE' WHERE id = 3 AND handle = 'ashe.mp3';
UPDATE app_user SET nickname = 'platformkid' WHERE id = 4 AND handle = 'platformkid';
UPDATE app_user SET nickname = 'lo.pressure' WHERE id = 5 AND handle = 'lopressure';
UPDATE app_user SET nickname = 'nightshift404' WHERE id = 6 AND handle = 'nightshift404';
UPDATE app_user SET nickname = 'solderdad' WHERE id = 7 AND handle = 'solderdad';
UPDATE app_user SET nickname = 'tapebin' WHERE id = 8 AND handle = 'tapebin';
UPDATE app_user SET nickname = 'scallion' WHERE id = 9 AND handle = 'scallion';
UPDATE app_user SET nickname = 'DJ EXIT 2' WHERE id = 10 AND handle = 'exit_two';
UPDATE app_user SET nickname = 'SUB ALLEY' WHERE id = 101 AND handle = 'sub_alley';
UPDATE app_user SET nickname = 'kuro.tape' WHERE id = 102 AND handle = 'kuro_tape';
UPDATE app_user SET nickname = 'moss808' WHERE id = 103 AND handle = 'moss_808';
UPDATE app_user SET nickname = 'STATIC BLOOM' WHERE id = 104 AND handle = 'static_bloom';
UPDATE app_user SET nickname = 'neon.fog' WHERE id = 105 AND handle = 'neon_fog';
UPDATE app_user SET nickname = 'cratedigger' WHERE id = 106 AND handle = 'crate_digger';
UPDATE app_user SET nickname = 'rawtransient' WHERE id = 107 AND handle = 'raw_transient';
UPDATE app_user SET nickname = 'echo.909' WHERE id = 108 AND handle = 'echo_909';
UPDATE app_user SET nickname = 'rustcoil' WHERE id = 109 AND handle = 'rust_coil';
UPDATE app_user SET nickname = 'late.metro' WHERE id = 110 AND handle = 'late_metro';

-- 2. 补充作品/评论/私信引用的种子用户（22~39 及会话占位账号 17，不含邮箱/手机/密码）
INSERT IGNORE INTO app_user (id, handle, nickname, avatar_hue, avatar, city, role, bio, followers_count, following_count, verified, status, created_at) VALUES
(17, 'cashfans1', 'cashfans1', 122, NULL, '成都', '音乐人', '本地演示账号', 0, 0, 0, 1, '2026-12-01 00:00:00'),
(22, 'fogmachine', 'FOGMACHINE', 168, '/avatars/seed-u1.jpg', '成都', '制作人', '做 dub techno，也修机器。', 1, 0, 1, 1, '2026-10-22 15:57:32'),
(23, 'lowpass.wav', 'lowpass.wav', 96, '/avatars/seed-u2.jpg', '上海', '音乐人', '只写 130 以下的东西。', 1, 0, 1, 1, '2026-10-21 15:57:32'),
(24, 'tapehead', 'tapehead', 42, '/avatars/seed-u3.jpg', '北京', '听众', '磁带、现场录音、旧电台。', 1, 0, 0, 1, '2026-10-20 15:57:32'),
(25, 'concreteear', 'concreteear', 210, '/avatars/seed-u4.jpg', '广州', '制作人', '混凝土里的低频。', 1, 0, 1, 1, '2026-10-19 15:57:32'),
(26, 'hallwayecho', 'hallwayecho', 288, '/avatars/seed-u5.jpg', '武汉', '音乐人', '混响是免费的，楼道也是。', 1, 0, 0, 1, '2026-10-18 15:57:32'),
(27, 'steamwhistle', 'steamwhistle', 12, '/avatars/seed-u6.jpg', '重庆', '听众', '夜里爬坡的时候听。', 1, 0, 0, 1, '2026-10-17 15:57:32'),
(28, 'blanktape', 'BLANKTAPE', 60, '/avatars/seed-u7.jpg', '杭州', '插件作者', '写一点没人用的工具。', 1, 0, 1, 1, '2026-10-16 15:57:32'),
(29, 'offbeat.909', 'offbeat.909', 330, '/avatars/seed-u8.jpg', '深圳', '音乐人', '909 的反拍才是心跳。', 1, 0, 1, 1, '2026-10-15 15:57:32'),
(30, 'zzztrap', 'zzztrap', 312, NULL, '成都', '制作人', 'trap 做多了会做梦。', 1, 0, 0, 1, '2026-12-03 15:14:09'),
(31, 'sleepless808', 'sleepless808', 24, NULL, '上海', '音乐人', '808 是心跳，不是鼓。', 1, 0, 0, 1, '2026-12-03 15:14:09'),
(32, 'vinyljunkie', 'vinyljunkie', 48, NULL, '北京', '听众', '只买不打折的。', 1, 0, 0, 1, '2026-12-03 15:14:09'),
(33, 'bassment', 'BASSMENT', 190, NULL, '重庆', '制作人', '低频是我们的方言。', 1, 0, 0, 1, '2026-12-03 15:14:09'),
(34, 'noiseneighbor', 'noiseneighbor', 275, NULL, '广州', '音乐人', '噪音也是采样。', 1, 0, 0, 1, '2026-12-03 15:14:09'),
(35, 'echochamber', 'echochamber', 160, NULL, '武汉', '制作人', '混响比朋友多。', 1, 0, 0, 1, '2026-12-03 15:14:09'),
(36, 'tapeonly', 'tapeonly', 96, NULL, '西安', '听众', '数字的不要。', 1, 0, 0, 1, '2026-12-03 15:14:09'),
(37, 'coldbrewbap', 'coldbrewbap', 210, NULL, '杭州', '音乐人', '94 bpm 刚刚好。', 1, 0, 0, 1, '2026-12-03 15:14:09'),
(38, 'offgridmc', 'offgrid', 140, NULL, '长沙', '听众', '线下才叫现场。', 0, 0, 0, 1, '2026-12-03 15:14:09'),
(39, 'grimekid', 'grimekid', 330, NULL, '深圳', '制作人', '140 起步，慢不下来。', 0, 0, 0, 1, '2026-12-03 15:14:09');

-- 3. 补充免费/开源与演示插件（28 条）
INSERT IGNORE INTO plugin (id, maker_id, name, category_id, price, rating, reviews_count, downloads, formats, os, version, file_size, hue, knobs, tagline, cover, covers, file_path, file_name, description, updated_at, created_at) VALUES
(101, 7, 'Vital', 1, 0.00, 4.9, 1842, 68400, 'VST3,AU,CLAP,LV2', 'Win,Mac,Linux', '1.5.5', '见官网', 200, 6, 'Vital Audio · 频谱调制波表合成器（基础版免费）', '/plugin-covers/seed-vital.jpg', NULL, 'https://vital.audio/', 'vital-official', '由 Matt Tytel（Vital Audio）开发的现代频谱波表合成器。支持拖拽式调制、实时频谱波表编辑与文字转波表，基础版官方永久免费（不含付费扩展音色包）。点击右下「下载」将前往官方页面获取安装包。', '2026-12-10 12:00:00', '2026-12-21 11:14:04'),
(102, 7, 'Surge XT', 1, 0.00, 4.9, 1264, 54200, 'VST3,AU,CLAP,LV2', 'Win,Mac,Linux', '1.4.0', '见官网', 24, 6, 'Surge Synth Team · 开源旗舰混合合成器（GPLv3）', '/plugin-covers/seed-surge-xt.jpg', NULL, 'https://surge-synthesizer.github.io/', 'surge-xt-official', 'Surge Synth Team 维护的开源混合合成器（GPLv3 协议）。双场景架构、12 种振荡器算法、丰富的滤波器与调制路由矩阵，内置大量预设与效果器链。点击右下「下载」将前往官方页面获取。', '2026-12-12 12:00:00', '2026-12-21 11:14:04'),
(103, 7, 'Dexed', 1, 0.00, 4.7, 892, 41600, 'VST3,AU,CLAP,LV2', 'Win,Mac,Linux', '1.1.1', '见官网', 148, 6, 'Digital Suburban · 开源 6 算子 FM 合成器（GPLv3）', '/plugin-covers/seed-dexed.jpg', NULL, 'https://asb2m10.github.io/dexed/', 'dexed-official', '由 Digital Suburban 开发的开源 FM 合成器（GPLv3 协议），精准复刻经典 DX7 六算子架构与 32 种算法，兼容原生 SysEx 音色库导入。点击右下「下载」将前往官方发布页。', '2026-11-28 12:00:00', '2026-12-21 11:14:04'),
(104, 7, 'Odin 2', 1, 0.00, 4.6, 538, 29400, 'VST3,AU,CLAP,LV2', 'Win,Mac,Linux', '2.4.2', '见官网', 210, 6, 'The Wave Warden · 开源 24 复音半模块化合成器', '/plugin-covers/seed-odin2.jpg', NULL, 'https://thewavewarden.com/odin2', 'odin2-official', 'The Wave Warden 开源半模块化合成器（GPLv3 协议）。提供模拟、波表、FM、PM、Vector 与 Chiptune 等 11 种振荡器模块及多款经典梯形/梳状滤波器。封面为官方开源界面截图。', '2026-11-20 12:00:00', '2026-12-21 11:14:04'),
(105, 7, 'Cardinal', 1, 0.00, 4.8, 645, 33800, 'VST3,AU,CLAP,LV2', 'Win,Mac,Linux', '26.01', '见官网', 225, 6, 'DISTRHO · 开源模块化机架合成器（GPLv3）', '/plugin-covers/seed-cardinal.jpg', '/plugin-covers/seed-cardinal.jpg,/plugin-covers/oss-cardinal-2.jpg,/plugin-covers/oss-cardinal-3.jpg,/plugin-covers/oss-cardinal-4.jpg', 'https://cardinal.kx.studio/', 'cardinal-official', 'DISTRHO 基于 VCV Rack 打造的完全开源模块化合成器插件（GPLv3 协议），无需联网或内购即可在 DAW 内使用上千个自由组合的 Eurorack 风格模块。封面为官方开源界面截图。', '2026-12-02 12:00:00', '2026-12-21 11:14:04'),
(106, 7, 'Valhalla Supermassive', 2, 0.00, 4.9, 2105, 76500, 'VST3,AU,AAX', 'Win,Mac', '6.0.1', '见官网', 265, 5, 'Valhalla DSP · 官方免费超大混响与延迟空间效果器', '/plugin-covers/seed-valhalla-supermassive.jpg', NULL, 'https://valhalladsp.com/shop/reverb/valhalla-supermassive/', 'supermassive-official', 'Valhalla DSP 官方永久免费的标志性空间效果器，擅长营造绵长星云式混响、颗粒延迟与庞大声场氛围，极适合地下电子、Ambient 与氛围嘻哈。点击右下「下载」前往官网免费获取。', '2026-12-15 12:00:00', '2026-12-21 11:14:04'),
(107, 7, 'TDR Nova', 2, 0.00, 4.8, 1340, 58900, 'VST3,AU,AAX', 'Win,Mac,Linux', '2.2.3', '见官网', 202, 5, 'Tokyo Dawn Labs · 官方免费并行动态均衡器', '/plugin-covers/seed-tdr-nova.jpg', NULL, 'https://www.tokyodawn.net/tdr-nova/', 'tdr-nova-official', 'Tokyo Dawn Labs 出品的免费并行动态均衡器（标准版永久免费）。结合参量 EQ 与多段动态压缩能力，自带频谱分析，混音修低频与去刺耳频段必备。点击右下「下载」前往官网获取。', '2026-12-08 12:00:00', '2026-12-21 11:14:04'),
(108, 7, 'Kilohearts Essentials', 2, 0.00, 4.8, 1188, 51300, 'VST3,AU,AAX', 'Win,Mac', '2.4.6', '见官网', 180, 6, 'Kilohearts · 官方免费 30+ 轻量效果器套装', '/plugin-covers/seed-khs-essentials.jpg', NULL, 'https://kilohearts.com/products/kilohearts_essentials', 'khs-essentials-official', 'Kilohearts 官方免费提供的 30 余款轻量级 Snap-in 效果器合集，涵盖失真、瞬态塑形、移相、梳状滤波、压缩、延迟与比特压缩等日常混音常用工具。点击右下「下载」前往官网。', '2026-12-05 12:00:00', '2026-12-21 11:14:04'),
(109, 7, 'Chow Tape Model', 2, 0.00, 4.8, 764, 36700, 'VST3,AU,CLAP,LV2', 'Win,Mac,Linux', '2.11.4', '见官网', 28, 5, 'Chowdhury DSP · 开源物理建模磁带饱和器（MIT）', '/plugin-covers/seed-chow-tape-model.jpg', '/plugin-covers/seed-chow-tape-model.jpg,/plugin-covers/oss-chow-2.jpg,/plugin-covers/oss-chow-3.jpg,/plugin-covers/oss-chow-4.jpg', 'https://github.com/jatinchowdhury18/AnalogTapeModel/releases', 'chow-tape-official', '最初为复刻 Sony TC-260 开盘机研发的开源物理建模磁带模拟插件（MIT 协议）。可细致调节磁滞饱和、偏磁、抖晃、损耗与降质纹理，lo-fi 与鼓组染色利器。封面拼合自官方开源界面截图。', '2026-11-30 12:00:00', '2026-12-21 11:14:04'),
(110, 7, 'Dragonfly Reverb', 2, 0.00, 4.6, 482, 26500, 'VST,AU,LV2', 'Win,Mac,Linux', '3.2.10', '见官网', 195, 5, 'Michael Willis · 开源大厅/板式/房间混响套件', '/plugin-covers/seed-dragonfly-reverb.jpg', '/plugin-covers/seed-dragonfly-reverb.jpg,/plugin-covers/oss-dragonfly-2.jpg,/plugin-covers/oss-dragonfly-3.jpg,/plugin-covers/oss-dragonfly-4.jpg', 'https://github.com/michaelwillis/dragonfly-reverb/releases', 'dragonfly-official', '由 Michael Willis 开发的开源混响全家桶（GPLv3 协议），包含 Hall、Room、Plate 与 Early Reflections 四款独立插件，CPU 占用低、声场干净自然。封面为官方开源界面截图。', '2026-11-18 12:00:00', '2026-12-21 11:14:04'),
(111, 7, 'Sitala', 3, 0.00, 4.7, 619, 34900, 'VST,AU,AAX', 'Win,Mac,Linux', '1.0.9', '见官网', 32, 6, 'Decomposer · 官方免费极简 16 打击垫鼓机（v1.0）', '/plugin-covers/seed-sitala.jpg', NULL, 'https://decomposer.de/sitala/', 'sitala-official', 'Decomposer 打造的经典极简 16 打击垫鼓机采样器（v1.0 为官方永久免费传统版本）。每个打击垫配齐 Shape、Compression、Tuning、Tone、Volume、Pan 六个直观旋钮，拖入采样即刻开做。', '2026-11-14 12:00:00', '2026-12-21 11:14:04'),
(112, 7, 'Speedrum Lite', 3, 0.00, 4.5, 314, 19800, 'VST,VST3,AU', 'Win,Mac,Linux', '1.0.3', '见官网', 165, 6, 'Apisonic Labs · 官方免费 MPC 风格 16 打击垫鼓机', '/plugin-covers/seed-speedrum-lite.jpg', NULL, 'https://www.apisonic-audio.com/', 'speedrum-lite-official', 'Apisonic Labs 官方免费的 MPC 风格 16 打击垫采样鼓机。支持多输出路由、起始点/衰减微调与音高包络，适合 Boom Bap 与 Trap 鼓组编排。点击右下「下载」前往官网。', '2026-11-22 12:00:00', '2026-12-21 11:14:04'),
(113, 8, 'Decent Sampler', 4, 0.00, 4.8, 926, 44100, 'VST3,AU,CLAP,AAX', 'Win,Mac,Linux', '1.49', '见官网', 36, 4, 'Decent Samples · 官方免费多平台采样引擎与免费库', '/plugin-covers/seed-decent-sampler.jpg', NULL, 'https://www.decentsamples.com/product/decent-sampler-plugin/', 'decent-sampler-official', 'Decent Samples 推出的免费采样器引擎，支持加载社区海量免费毛毡钢琴、原声木吉他、复古磁带弦乐与实验音效采样库（Pianobook 等生态兼容）。点击右下「下载」前往官方页面。', '2026-12-11 12:00:00', '2026-12-21 11:14:04'),
(114, 8, 'Spitfire LABS', 4, 0.00, 4.8, 1084, 49600, 'VST,VST3,AU,AAX', 'Win,Mac', '2.0', '见官网', 215, 3, 'Spitfire Audio · 官方免费原声与氛围采样音色库', '/plugin-covers/seed-spitfire-labs.jpg', NULL, 'https://labs.spitfireaudio.com/', 'labs-official', 'Spitfire Audio 出品的知名免费原声与氛围采样乐器系列（含柔和钢琴、弦乐、合成器垫底与实验打击乐等免费音色包，现已整合至官方 Splice Instrument 免费生态）。', '2026-12-06 12:00:00', '2026-12-21 11:14:04'),
(115, 8, 'Surge XT 开源预设库', 5, 0.00, 4.7, 388, 22400, 'Surge XT', 'Win,Mac,Linux', '1.4', '见官网', 26, 4, 'Surge Synth Team · 官方内置与社区开源预设合集', '/plugin-covers/seed-surge-patches.jpg', NULL, 'https://github.com/surge-synthesizer/surge', 'surge-patches-official', '随 Surge XT 一同开源维护的官方与社区预设包，覆盖 Bass、Lead、Pad、Pluck、SFX 与节奏纹理等上千个可直接用于商业与地下电子制作的音色预设。点击右下「下载」前往开源仓库。', '2026-12-09 12:00:00', '2026-12-21 11:14:04'),
(116, 8, 'Vital 出厂波表与预设', 5, 0.00, 4.8, 542, 31200, 'Vital', 'Win,Mac,Linux', '1.5', '见官网', 252, 4, 'Vital Audio · 官方免费版出厂波表与精选预设包', '/plugin-covers/seed-vital-presets.jpg', NULL, 'https://vital.audio/', 'vital-presets-official', 'Vital 免费版官方自带的波表资源与精选合成器预设合集，包含 75 个出厂预设与 25 组高质量频谱波表，覆盖 Future Bass、Techno、Trap 与氛围织体。点击右下「下载」前往官网。', '2026-12-10 12:00:00', '2026-12-21 11:14:04'),
(117, 7, 'ChowMultiTool', 2, 0.00, 4.8, 416, 28600, 'VST3,AU,CLAP,LV2', 'Win,Mac,Linux', '1.0.0', '见官网', 190, 5, 'Chowdhury DSP · 开源多合一混音工具箱（GPLv3）', '/plugin-covers/oss-multitool-1.jpg', '/plugin-covers/oss-multitool-1.jpg,/plugin-covers/oss-multitool-2.jpg,/plugin-covers/oss-multitool-3.jpg,/plugin-covers/oss-multitool-4.jpg', 'https://chowdsp.com/products.html', 'chowmultitool-official', 'Chowdhury DSP 出品的开源多工具音频处理器，集成手绘均衡器、分频器、波表失真与数学曲线塑形器。内含 4 张官方开源界面截图，切换时可体验多模块界面展示。', '2026-12-14 10:00:00', '2026-12-21 14:06:04'),
(118, 7, 'BYOD', 2, 0.00, 4.9, 512, 34200, 'VST3,AU,CLAP,LV2', 'Win,Mac,Linux', '2.0.0', '见官网', 18, 6, 'Chowdhury DSP · 开源自组失真效果器机架（GPLv3）', '/plugin-covers/oss-byod-1.jpg', '/plugin-covers/oss-byod-1.jpg,/plugin-covers/oss-byod-2.jpg', 'https://chowdsp.com/products.html', 'byod-official', 'Build-Your-Own-Distortion 开源失真与吉他单块自由串接机架，内含几十种物理建模削波、均衡、箱体与调制模块。含官方全界面截图与电路参考图（宽高比不同，自动适配弹窗）。', '2026-12-13 10:00:00', '2026-12-21 14:06:04'),
(119, 7, 'Bespoke Synth', 1, 0.00, 4.8, 398, 24900, 'VST3,LV2,Standalone', 'Win,Mac,Linux', '1.3.0', '见官网', 265, 6, 'Ryan Challinor · 开源自由连线模块化合成工作站', '/plugin-covers/oss-bespoke-1.jpg', '/plugin-covers/oss-bespoke-1.jpg,/plugin-covers/oss-bespoke-2.jpg', 'https://www.bespokesynth.com', 'bespokesynth-official', '面向现场即兴与实验电子制作的开源软件模块化 DAW/合成器，支持在画布上自由拖拽连接振荡器、音序器与第三方 VST3/LV2 插件。', '2026-12-11 10:00:00', '2026-12-21 14:06:04'),
(120, 7, 'Neural Amp Modeler', 2, 0.00, 4.9, 745, 48700, 'VST3,AU,Standalone', 'Win,Mac,Linux', '0.7.13', '见官网', 210, 5, 'Steven Atkinson · 开源神经网络箱头模拟插件（MIT）', '/plugin-covers/oss-nam-1.jpg', '/plugin-covers/oss-nam-1.jpg', 'https://www.neuralampmodeler.com', 'nam-official', '基于深度神经网络的开源吉他/贝斯音箱与单块建模引擎（MIT 协议），可加载社区海量真实采样硬件模型。点击右下「下载」前往官方网站。', '2026-12-16 10:00:00', '2026-12-21 14:06:04'),
(121, 8, '地下黑胶切片库 Vol.1', 4, 0.00, 4.8, 264, 18900, 'WAV,FLAC', 'Win,Mac,Linux', '1.2', '486 MB', 36, 4, '160 段免版税老唱片底噪、和弦碎片与鼓点 Break', '/plugin-covers/pack-vinyl-1.jpg', '/plugin-covers/pack-vinyl-1.jpg,/plugin-covers/pack-vinyl-2.jpg,/plugin-covers/pack-vinyl-3.jpg,/plugin-covers/pack-vinyl-4.jpg', NULL, NULL, '精选实录黑胶纹理、70 年代灵魂乐切片风格和弦与模拟唱针底噪，24-bit/48kHz 无损 WAV 直拖 DAW，适合 Boom Bap 与 Lo-Fi Hip-Hop。', '2026-12-07 15:00:00', '2026-12-21 14:06:04'),
(122, 8, '午夜 Club 鼓组 One-Shots', 3, 0.00, 4.7, 198, 16400, 'WAV,MPC,Ableton', 'Win,Mac,Linux', '2.1', '214 MB', 320, 6, '240 枚紧凑底鼓、脆军鼓与仓库金属打击乐单发采样', '/plugin-covers/pack-club-1.jpg', '/plugin-covers/pack-club-1.jpg,/plugin-covers/pack-club-2.jpg,/plugin-covers/pack-club-3.jpg,/plugin-covers/pack-club-4.jpg', NULL, NULL, '面向地下 Techno、Breakbeat 与 Electro 现场调音的鼓组 One-Shots，经过模拟总线微压缩处理，低频干净、穿透力强。', '2026-12-04 18:00:00', '2026-12-21 14:06:04'),
(123, 8, '街头喷漆噪音 Texture Pack', 4, 0.00, 4.6, 142, 11800, 'WAV', 'Win,Mac,Linux', '1.0', '312 MB', 14, 3, '城市夜巷、铁门敲击与喷漆罐气声实录环境纹理', '/plugin-covers/pack-spray-1.jpg', '/plugin-covers/pack-spray-1.jpg,/plugin-covers/pack-spray-2.jpg,/plugin-covers/pack-spray-3.jpg,/plugin-covers/pack-spray-4.jpg', NULL, NULL, '包含 90 段长时程环境床底与短促撞击音效，适合用来铺垫地下嘻哈前奏氛围、工业电子过渡与侧链抽吸背景层。', '2026-12-01 20:00:00', '2026-12-21 14:06:04'),
(124, 8, '模拟磁带 Warmth 鼓循环', 4, 0.00, 4.8, 221, 15200, 'WAV,REX', 'Win,Mac', '1.1', '278 MB', 28, 4, '84–96 BPM 开盘机过带录制的复古鼓点循环', '/plugin-covers/pack-tape-1.jpg', '/plugin-covers/pack-tape-1.jpg,/plugin-covers/pack-tape-2.jpg,/plugin-covers/pack-tape-3.jpg', NULL, NULL, '每一条 Drum Loop 均通过二轨磁带机微过载回录，保留柔和瞬态与自然摇晃律动，附带分轨 Kick/Snare/Hat Stem。', '2026-11-29 12:00:00', '2026-12-21 14:06:04'),
(125, 8, 'Neon Bass 地下低音预设', 5, 0.00, 4.7, 173, 13600, 'Vital,Surge XT', 'Win,Mac,Linux', '1.4', '18.4 MB', 280, 5, '64 组 Reese Bass、808 与 Acid 合成低音预设', '/plugin-covers/pack-neon-1.jpg', '/plugin-covers/pack-neon-1.jpg,/plugin-covers/pack-neon-2.jpg,/plugin-covers/pack-neon-3.jpg', NULL, NULL, '兼容 Vital 与 Surge XT 免费版，预设均已绑定 4 个常用宏旋钮（Filter、Drive、Sub、Glide），适合 UK Bass、Trap 与暗黑电子。', '2026-12-03 16:00:00', '2026-12-21 14:06:04'),
(126, 8, 'Lo-Fi Tape Keys 键盘采样', 4, 0.00, 4.8, 205, 14700, 'WAV,Decent Sampler', 'Win,Mac,Linux', '1.0', '340 MB', 42, 4, '走带电钢、立式毛毡钢琴与失真风琴多力度采样', '/plugin-covers/pack-lofi-1.jpg', '/plugin-covers/pack-lofi-1.jpg,/plugin-covers/pack-lofi-2.jpg,/plugin-covers/pack-lofi-3.jpg', NULL, NULL, '可直接拖入 Decent Sampler 免费版演奏，含三层力度与轻微音高漂移，一键做出温暖朦胧的深夜旋律铺底。', '2026-11-25 14:00:00', '2026-12-21 14:06:04'),
(127, 8, 'Warehouse Breakbeat 碎拍鼓包', 3, 0.00, 4.7, 159, 12900, 'WAV,Ableton', 'Win,Mac,Linux', '1.3', '196 MB', 205, 6, '128–142 BPM 经典碎拍、Jungle 切片与打击乐工程', '/plugin-covers/pack-break-1.jpg', '/plugin-covers/pack-break-1.jpg,/plugin-covers/pack-break-2.jpg,/plugin-covers/pack-break-3.jpg', NULL, NULL, '按 BPM 分类整理的 110 段 Breakbeat 碎拍与高能 Roll 过门，包含干声与轻微沙砾失真双版本，即拖即切。', '2026-12-05 21:00:00', '2026-12-21 14:06:04'),
(128, 8, 'Grime & UK Garage 音色预设', 5, 0.00, 4.6, 131, 10800, 'Vital,Dexed', 'Win,Mac,Linux', '1.0', '12.6 MB', 160, 4, '50 组 Square Lead、FM Organ 与跳动 Bass 预设', '/plugin-covers/pack-ukg-1.jpg', '/plugin-covers/pack-ukg-1.jpg,/plugin-covers/pack-ukg-2.jpg,/plugin-covers/pack-ukg-3.jpg', NULL, NULL, '覆盖经典 Grime 方波主音、Dexed 复古 M1 风格管风琴低音与 2-Step 弹跳调制和弦，适配免费开源合成器生态。', '2026-11-27 19:00:00', '2026-12-21 14:06:04');

-- 4. 同步作品 1~8（英文嘻哈命名/封面/音频路径/歌词/评论数）
UPDATE track SET artist_id = 1, title = 'LAST TRAIN 2 NOWHERE', genre_id = 1, bpm = 88, musical_key = 'F 小调', duration_sec = 155, plays = 48218, likes_count = 3128, comments_count = 7, cover = '/track-covers/art-t1.jpg', audio_path = '/track-audio/seed-t1.wav', audio_name = 'last_train_88bpm_Fmin.wav', blurb = '35mm subway echo chopped over dusty swung drums. Recorded after midnight.', lyrics = '[00:00] Last train humming underneath the floor
[00:18] Flickering tube lights bleeding through the door
[00:36] Chopped every sentence right into the snare
[00:54] Only low end and cold breathing in the air
[01:12] Every stop behind me, rhythm moves ahead
[01:36] You keep asking when I drop this tape
[01:58] Wait till every neon sign goes black
[02:24] Underground never sleeps, we run it back', spec_json = '{"bpm": 88, "hat": "x.x.x.x.x.x.x.xx", "bass": [0, null, null, null, null, null, -2, null, null, null, 3, null, null, null, null, null], "kick": "x.....x...x.....", "root": 41, "chord": [0, 3, 7, 10], "snare": "....x.......x...", "swing": 0.16, "bassWave": "triangle"}' WHERE id = 1;
UPDATE track SET artist_id = 2, title = 'STATIC PULSE', genre_id = 5, bpm = 132, musical_key = 'G 小调', duration_sec = 58, plays = 21905, likes_count = 1688, comments_count = 4, cover = '/track-covers/art-t2.jpg', audio_path = '/track-audio/seed-t2.wav', audio_name = 'static_pulse_132bpm_Gmin.wav', blurb = 'Cold modular bassline and metallic percussion built for dark sound systems.', lyrics = NULL, spec_json = '{"bpm": 132, "hat": "..x...x...x...xx", "bass": [0, null, null, 0, null, null, 5, null, null, null, 3, null, 7, null, null, null], "kick": "x.........x.....", "root": 43, "snare": "....x.......x...", "swing": 0.22, "bassWave": "sawtooth"}' WHERE id = 2;
UPDATE track SET artist_id = 3, title = 'MIDNIGHT DRIFT (808)', genre_id = 3, bpm = 140, musical_key = 'C# 小调', duration_sec = 158, plays = 96086, likes_count = 8840, comments_count = 8, cover = '/track-covers/art-t3.jpg', audio_path = '/track-audio/seed-t3.wav', audio_name = 'midnight_drift_140bpm_Csmin.wav', blurb = 'Distorted Memphis cowbell & crimson taillights down an empty tunnel.', lyrics = '[00:00] Mist rolling heavy past the bridge concrete
[00:22] 808 hugging every corner of the street
[00:45] Wipers catching off-beat hi-hat ticks
[01:08] Red taillights stretching through the rain-soaked mist
[01:34] City only wakes up past 2 AM
[02:02] Keep the chorus dim, let the sub speak loud
[02:28] Drop into fifth gear, leave the noise outside', spec_json = '{"bpm": 140, "hat": "xxxxxxxxxxxxxxxx", "bass": [0, null, null, null, null, null, 0, null, 3, null, null, null, null, null, -2, null], "kick": "x.....x.x.......", "root": 37, "snare": "....x.......x...", "swing": 0, "long808": true, "bassWave": "sine"}' WHERE id = 3;
UPDATE track SET artist_id = 6, title = '17TH FLOOR', genre_id = 4, bpm = 142, musical_key = 'A 小调', duration_sec = 56, plays = 33582, likes_count = 2401, comments_count = 4, cover = '/track-covers/art-t4.jpg', audio_path = '/track-audio/seed-t4.wav', audio_name = '17th_floor_142bpm_Amin.wav', blurb = 'Gliding drill 808s and fog-drenched concrete acoustics.', lyrics = NULL, spec_json = '{"bpm": 142, "hat": "x.xx.x.xx.x.xxx.", "bass": [0, null, null, null, null, null, null, null, 3, null, 1, null, null, null, null, null], "kick": "x.......x.x.....", "root": 33, "snare": "......x.......x.", "swing": 0, "long808": true, "bassWave": "sine"}' WHERE id = 4;
UPDATE track SET artist_id = 5, title = 'PATCH CORD KNOT', genre_id = 6, bpm = 72, musical_key = 'E 小调', duration_sec = 63, plays = 12871, likes_count = 1032, comments_count = 4, cover = '/track-covers/art-t5.jpg', audio_path = '/track-audio/seed-t5.wav', audio_name = 'patch_cord_knot_72bpm_Emin.wav', blurb = 'Heavy tape delay stabs on an open reel loop, 72 BPM deep dub.', lyrics = NULL, spec_json = '{"bpm": 72, "hat": "..x...x...x...x.", "bass": [0, null, 0, null, null, null, 7, null, 5, null, null, null, 3, null, null, null], "kick": "x.......x.......", "root": 40, "chord": [0, 7, 10, 15], "snare": "........x.......", "swing": 0.08, "bassWave": "sine"}' WHERE id = 5;
UPDATE track SET artist_id = 4, title = 'ROOFTOP CASSETTE', genre_id = 7, bpm = 82, musical_key = 'D 大调', duration_sec = 59, plays = 18351, likes_count = 1977, comments_count = 4, cover = '/track-covers/art-t6.jpg', audio_path = '/track-audio/seed-t6.wav', audio_name = 'rooftop_cassette_82bpm_Dmaj.wav', blurb = 'Warm Polaroid Rhodes chords and dusty vinyl crackle over dusk power lines.', lyrics = NULL, spec_json = '{"bpm": 82, "hat": "x.x.x.x.x.x.x.xx", "bass": [0, null, null, null, null, null, null, null, 5, null, null, null, 7, null, null, null], "kick": "x.....x...x.....", "root": 38, "chord": [0, 4, 7, 11], "snare": "....x.......x...", "swing": 0.16, "bassWave": "triangle"}' WHERE id = 6;
UPDATE track SET artist_id = 2, title = 'BLACKOUT.EXE', genre_id = 8, bpm = 174, musical_key = 'B 小调', duration_sec = 48, plays = 7413, likes_count = 640, comments_count = 4, cover = '/track-covers/art-t7.jpg', audio_path = '/track-audio/seed-t7.wav', audio_name = 'blackout_exe_174bpm_Bmin.wav', blurb = 'Chopped 174 BPM breakcore static ripped straight out of a photocopied zine.', lyrics = NULL, spec_json = '{"bpm": 174, "hat": "x.x.x.x.x.x.x.x.", "bass": [0, null, null, null, null, null, null, null, -2, null, null, null, null, null, null, null], "kick": "x.x.......x.x...", "root": 35, "snare": "....x..x.x..x..x", "swing": 0, "bassWave": "sawtooth"}' WHERE id = 7;
UPDATE track SET artist_id = 3, title = 'RED OIL & ICE', genre_id = 2, bpm = 136, musical_key = 'D# 小调', duration_sec = 148, plays = 61292, likes_count = 5263, comments_count = 18, cover = '/track-covers/art-t8.jpg', audio_path = '/track-audio/seed-t8.wav', audio_name = 'red_oil_ice_136bpm_Dsmin.wav', blurb = 'Recorded at 3 AM under buzzing lights. Raw tape saturation on the drum bus.', lyrics = '[00:00] Cold wind cutting past the overpass glow
[00:20] Studio lights still humming at three in the dark
[00:42] Run the whole drum bus straight through tape
[01:05] When that hook drops, everybody feels the floor
[01:38] Rolling from the basement till the sunrise hits
[02:15] No formulas, just play it back loud', spec_json = '{"bpm": 136, "hat": "x.x.xxx.x.x.x.xx", "bass": [0, null, null, null, null, null, 0, null, null, null, 5, null, null, null, null, null], "kick": "x.....x...x.....", "root": 39, "snare": "........x.......", "swing": 0, "long808": true, "bassWave": "sine"}' WHERE id = 8;

-- 5. 补充作品 9~18（10 条）
INSERT IGNORE INTO track (id, artist_id, title, genre_id, bpm, musical_key, duration_sec, plays, likes_count, comments_count, cover, audio_path, audio_name, blurb, lyrics, spec_json, released_at, created_at) VALUES
(9, 3, 'STILL RAININ'' IN 028', 13, 144, 'G 小调', 62, 28413, 2190, 5, '/track-covers/art-t9.jpg', '/track-audio/seed-t9.wav', 'still_rainin_028_144bpm_Gmin.wav', 'Late-night emo rap demo. Rain on the windshield, raw 808 distortion left untouched.', '[00:00] Rain hitting hard on the tin roof tonight
[00:10] Blur of purple streetlights on the wet glass line
[00:22] Push the sub until the window frames shake
[00:34] Nothing left inside except drums and cold air
[00:46] Leave this verse underground till the morning fades', NULL, '2026-12-19 16:34:46', '2026-12-19 16:34:46'),
(10, 3, 'SUBZERO COUPE', 3, 130, 'C 小调', 55, 19640, 1520, 4, '/track-covers/art-t10.jpg', '/track-audio/seed-t10.wav', 'subzero_coupe_130bpm_Cmin.wav', 'Instrumental phonk cut — frosted headlights, cowbell and clipped sub.', NULL, NULL, '2026-12-17 16:34:46', '2026-12-17 16:34:46'),
(11, 1, '3:30 AM NOODLES', 1, 92, 'D 小调', 65, 15280, 1340, 5, '/track-covers/art-t11.jpg', '/track-audio/seed-t11.wav', '330am_noodles_92bpm_Dmin.wav', 'Dusty electric piano bounced to old cassette. Late-night writing loop.', '[00:00] Kettle hits a boil right before the intro plays
[00:12] Dust still sitting on the record in the corner
[00:24] Snare dragging half a beat like a midnight bus
[00:38] Keep it simple, one honest bar is enough
[00:52] Kill the ceiling light, save the hook for tomorrow', NULL, '2026-12-18 16:34:46', '2026-12-18 16:34:46'),
(12, 22, 'OVERPASS ECHO', 2, 138, 'F# 小调', 57, 11890, 912, 3, '/track-covers/art-t12.jpg', '/track-audio/seed-t12.wav', 'overpass_echo_138bpm_Fsmin.wav', 'Ambient highway noise layered underneath a stark trap instrumental.', NULL, NULL, '2026-12-16 16:34:46', '2026-12-16 16:34:46'),
(13, 23, 'WAREHOUSE 118', 24, 128, 'A 小调', 60, 23450, 1844, 4, '/track-covers/art-t13.jpg', '/track-audio/seed-t13.wav', 'warehouse_118_128bpm_Amin.wav', 'Four-on-the-floor concrete warmup cut with resonant acid bass.', NULL, NULL, '2026-12-15 16:34:46', '2026-12-15 16:34:46'),
(14, 4, 'DARKROOM CHEMICALS', 7, 78, 'Eb 大调', 62, 14320, 1265, 3, '/track-covers/art-t14.jpg', '/track-audio/seed-t14.wav', 'darkroom_chemicals_78bpm_Ebmaj.wav', 'Crimson safelight lo-fi sketch with slow analog flutter and grain.', NULL, NULL, '2026-12-14 16:34:46', '2026-12-14 16:34:46'),
(15, 6, 'NOCTURNE 04', 4, 144, 'E 小调', 58, 31033, 2610, 24, '/track-covers/art-t15.jpg', '/track-audio/seed-t15.wav', 'nocturne_04_144bpm_Emin.wav', 'Sliding 808s and triplet hats built for a one-take midnight freestyle.', '[00:00] Station announcement fades, kick slams right through
[00:11] Triplet hats racing down the midnight steel rail
[00:23] Nobody rushing the deadline, let the pocket breathe
[00:36] Keep the reverb tight so the voice hits close
[00:47] End of the line, roll straight into the next track', NULL, '2026-12-20 16:34:46', '2026-12-20 16:34:46'),
(16, 25, 'SUB TEST 40HZ', 5, 134, 'Bb 小调', 56, 9870, 745, 3, '/track-covers/art-t16.jpg', '/track-audio/seed-t16.wav', 'sub_test_40hz_134bpm_Bbmin.wav', 'Low-end hallway resonance check. Headphones or subwoofer recommended.', NULL, NULL, '2026-12-13 16:34:46', '2026-12-13 16:34:46'),
(17, 26, 'DEAD LIGHTS', 13, 140, 'C# 小调', 62, 17658, 1488, 5, '/track-covers/art-t17.jpg', '/track-audio/seed-t17.wav', 'dead_lights_140bpm_Csmin.wav', 'Cracked-mirror emo rap hook hummed at a red light and tracked in two hours.', '[00:00] Three bikes idling at the crosswalk in the dark
[00:10] Sixty-second red light wrote the first two bars
[00:22] Green snaps on, 808 riding out the lane
[00:36] Don''t chase charts, just get the mix clean
[00:49] City never sleeps and neither does the interface', NULL, '2026-12-21 04:34:46', '2026-12-21 04:34:46'),
(18, 5, 'DEGAUSS', 31, 66, 'Ab 大调', 65, 8140, 692, 3, '/track-covers/art-t18.jpg', '/track-audio/seed-t18.wav', 'degauss_66bpm_Abmaj.wav', 'Slow breathing tape haze and monochrome ambient drone for 4 AM cooldowns.', NULL, NULL, '2026-12-12 16:34:46', '2026-12-12 16:34:46');

-- 6. 补充作品时间轴评论（112 条，含 NOCTURNE 04 波形弹幕评论）
INSERT IGNORE INTO track_comment (id, track_id, user_id, at_sec, body, created_at) VALUES
(1, 8, 2, 42, '0:42 这个 Drop 进来太炸了，底鼓收得很干净', '2026-12-21 12:52:17'),
(2, 8, 5, 18, '前奏环境声铺得很有画面感', '2026-12-21 07:52:17'),
(3, 8, 1, 78, '人声稍微再往后拉 1dB 感觉更融', '2026-12-20 15:52:17'),
(4, 3, 4, 45, '这段 Phonk 牛铃和雨声绝配', '2026-12-21 10:52:17'),
(5, 3, 6, 94, '低频厚度正好，车里放肯定爽', '2026-12-19 15:52:17'),
(6, 1, 3, 36, '磁带采样切片很有老味道', '2026-12-21 03:52:17'),
(101, 8, 22, 4, '一进来这个暗底铺得真稳，耳机瞬间安静了', '2026-12-20 14:34:46'),
(102, 8, 4, 11, '前奏低通慢慢打开的感觉很舒服', '2026-12-20 17:34:46'),
(103, 8, 23, 24, '这里 hi-hat 滚奏加得很克制，没有抢人声', '2026-12-20 19:34:46'),
(104, 8, 6, 33, '马上要炸了，这半小节抽空太懂了', '2026-12-20 21:34:46'),
(105, 8, 25, 45, '45 秒底鼓和 808 的相位听着完全没打架', '2026-12-20 23:34:46'),
(106, 8, 26, 54, '副歌第二句压着反拍进，鸡皮疙瘩起来了', '2026-12-21 01:34:46'),
(107, 8, 7, 65, '这轨总线是不是挂了磁带饱和？质感很粗粝', '2026-12-21 03:34:46'),
(108, 8, 8, 72, '九眼桥半夜放这首绝对全场晃', '2026-12-21 05:34:46'),
(109, 8, 9, 86, '过渡段稍微收掉一点高频，后面更顶', '2026-12-21 07:34:46'),
(110, 8, 10, 98, '周末 set 想把这首接在 138BPM 的过渡里', '2026-12-21 09:34:46'),
(111, 8, 24, 108, '后半段这个 pluck 旋律洗脑了', '2026-12-21 11:34:46'),
(112, 8, 22, 116, '1:56 这里人声双轨稍微打开一点左右声像会更宽', '2026-12-21 12:34:46'),
(113, 8, 3, 127, '谢大家建议，下版把底鼓 60Hz 再修干净点', '2026-12-21 13:34:46'),
(114, 8, 2, 136, '2:16 尾奏不急着切，留点混响余韵刚刚好', '2026-12-21 14:34:46'),
(115, 8, 5, 144, '循环第三遍了，凌晨三点必备', '2026-12-21 15:54:46'),
(116, 1, 2, 12, '铁轨感一出来就对了', '2026-12-16 16:34:46'),
(117, 1, 4, 28, '军鼓 swing 摆得很松，有 90 年代内味', '2026-12-17 16:34:46'),
(118, 1, 22, 54, '电钢琴和弦走得真耐听', '2026-12-18 16:34:46'),
(119, 1, 25, 76, '76 秒这里贝斯补了一脚，稳住整首歌', '2026-12-19 16:34:46'),
(120, 1, 8, 104, '这个炒豆声音量控得刚好，不吵耳朵', '2026-12-20 12:34:46'),
(121, 1, 26, 134, '坐末班地铁听这首确实有画面', '2026-12-21 02:34:46'),
(122, 2, 1, 8, '前奏氛围挺冷，适合深夜戴耳机', '2026-12-15 16:34:46'),
(123, 2, 23, 20, '低音线一抖整个空间都起来了', '2026-12-17 16:34:46'),
(124, 2, 25, 34, 'UK Bass 这股弹性拿捏住了', '2026-12-19 16:34:46'),
(125, 2, 10, 48, '俱乐部大音箱放应该很炸', '2026-12-20 21:34:46'),
(126, 3, 2, 14, '808 失真度太狠了，直接顶满', '2026-12-15 16:34:46'),
(127, 3, 22, 32, '牛铃高八度叠一层应该更亮', '2026-12-16 16:34:46'),
(128, 3, 9, 62, '开夜车歌单直接收藏了', '2026-12-18 16:34:46'),
(129, 3, 24, 78, '这一段鼓组切得很利落', '2026-12-19 16:34:46'),
(130, 3, 1, 118, '暗一点确实比亮副歌更耐听', '2026-12-20 08:34:46'),
(131, 3, 23, 144, '尾段渐弱收得很顺', '2026-12-21 08:34:46'),
(132, 4, 3, 10, '这个 Drill 滑音 808 滑得真顺', '2026-12-16 16:34:46'),
(133, 4, 26, 22, '三连音踩镲位置卡得很刁', '2026-12-18 16:34:46'),
(134, 4, 2, 35, '35 秒的 snare 拍子偏后很有攻击性', '2026-12-20 16:34:46'),
(135, 4, 22, 46, '求放个纯伴奏版想填词', '2026-12-21 06:34:46'),
(136, 5, 4, 12, '延迟 feedback 尾巴拖得太迷幻了', '2026-12-14 16:34:46'),
(137, 5, 25, 28, '72BPM 听着特别像地下室水汽', '2026-12-16 16:34:46'),
(138, 5, 7, 44, '这种 dub stab 怎么调都不过时', '2026-12-19 16:34:46'),
(139, 5, 24, 55, '闭眼听真的会陷进去', '2026-12-21 00:34:46'),
(140, 6, 1, 9, '颤音电钢琴一响整个人都松下来了', '2026-12-15 16:34:46'),
(141, 6, 9, 24, '码字循环神曲，不吵不闹', '2026-12-17 16:34:46'),
(142, 6, 26, 39, '后半段底鼓再暖一点就满分了', '2026-12-19 16:34:46'),
(143, 6, 8, 51, '有种旧磁带慢慢停下来的质感', '2026-12-21 04:34:46'),
(144, 7, 23, 8, '174BPM 脑子直接跟着碎拍跑', '2026-12-16 16:34:46'),
(145, 7, 6, 19, '19 秒这段军鼓切碎太爽了', '2026-12-18 16:34:46'),
(146, 7, 22, 31, '工业味够冲，很适合做视觉配乐', '2026-12-20 16:34:46'),
(147, 7, 5, 41, '收尾利落不拖沓', '2026-12-21 07:34:46'),
(148, 9, 2, 6, '灰烬连着发的这两首 Trap 氛围真统一', '2026-12-19 22:34:46'),
(149, 9, 22, 16, 'G 小调这个冷底色太正了', '2026-12-20 04:34:46'),
(150, 9, 6, 27, '27 秒低频进来直接把人按住', '2026-12-20 12:34:46'),
(151, 9, 26, 39, '这个 808 毛边保留得好，太干净反而没味', '2026-12-20 22:34:46'),
(152, 9, 1, 51, '下次现场一定要放这一首', '2026-12-21 10:34:46'),
(153, 10, 4, 10, '没有歌词反而更纯粹，适合垫视频', '2026-12-18 16:34:46'),
(154, 10, 23, 24, '牛铃音色狠，压得很结实', '2026-12-19 16:34:46'),
(155, 10, 10, 38, '跑步配速直接拉起来', '2026-12-20 20:34:46'),
(156, 10, 25, 48, '低音饱和度再收 5% 应该更耐听', '2026-12-21 09:34:46'),
(157, 11, 4, 8, '歌名太真实了哈哈，凌晨刚煮完', '2026-12-19 16:34:46'),
(158, 11, 3, 20, '阿鬼写词还是这么生活化', '2026-12-20 02:34:46'),
(159, 11, 24, 34, '军鼓拖那半拍太有灵魂了', '2026-12-20 16:34:46'),
(160, 11, 9, 47, '闭着眼循环了一整碗面的时间', '2026-12-21 05:34:46'),
(161, 11, 2, 58, '这轨做个 EP 结尾曲绝对合适', '2026-12-21 13:34:46'),
(162, 12, 3, 11, '底噪融得真自然，一点不脏', '2026-12-17 16:34:46'),
(163, 12, 26, 26, '很适合直接上去录一段 melody rap', '2026-12-19 16:34:46'),
(164, 12, 25, 42, '42 秒踩镲切花很灵动', '2026-12-21 01:34:46'),
(165, 13, 10, 9, '标准暖场四四拍，开场稳', '2026-12-16 16:34:46'),
(166, 13, 22, 23, '酸味 bassline Filter 扫得很干净', '2026-12-18 16:34:46'),
(167, 13, 2, 39, '仓库混响听感太对味了', '2026-12-20 12:34:46'),
(168, 13, 7, 50, '这个 kick 的瞬态打得很扎', '2026-12-21 10:34:46'),
(169, 14, 1, 12, '很像老唱片机里飘出来的下午茶', '2026-12-15 16:34:46'),
(170, 14, 9, 29, '写代码的时候单曲循环不腻', '2026-12-18 16:34:46'),
(171, 14, 24, 46, '和弦转折很温柔', '2026-12-20 22:34:46'),
(172, 15, 2, 7, '报站声接进来的脑洞太好了', '2026-12-20 18:34:46'),
(173, 15, 3, 19, '这段 flow 卡得真紧，听着爽', '2026-12-21 00:34:46'),
(174, 15, 22, 31, '滑动 808 音高很准没飘', '2026-12-21 05:34:46'),
(175, 15, 26, 44, 'Drill 里混进中文韵脚听感意外地融', '2026-12-21 11:34:46'),
(176, 15, 4, 53, '下一轨什么时候端上来', '2026-12-21 15:34:46'),
(177, 16, 23, 12, '戴开放式耳机也能听到这个下潜', '2026-12-15 16:34:46'),
(178, 16, 10, 29, '贝斯跳动的弹性非常适合跳舞', '2026-12-18 16:34:46'),
(179, 16, 5, 44, '楼道混响很有空间辨识度', '2026-12-21 02:34:46'),
(180, 17, 3, 9, '路口写出来的副歌就是直给', '2026-12-21 06:34:46'),
(181, 17, 22, 22, '22 秒绿灯一亮那一下真对味', '2026-12-21 08:34:46'),
(182, 17, 1, 35, 'Trap 鼓组做得越来越紧实了', '2026-12-21 11:34:46'),
(183, 17, 6, 49, '歌词接地气不装，好评', '2026-12-21 14:34:46'),
(184, 17, 24, 56, '循环着等天亮', '2026-12-21 16:04:46'),
(185, 18, 4, 15, '睡前放空神器，泛音飘得很舒服', '2026-12-14 16:34:46'),
(186, 18, 25, 36, '空气底噪让整个场变得特别宽', '2026-12-17 16:34:46'),
(187, 18, 1, 54, '安静下来的五分钟全靠这轨', '2026-12-20 22:34:46'),
(188, 15, 17, 6, '有点东西', '2026-12-22 16:24:04'),
(189, 15, 1, 2, '开头那一下空城底噪氛围直接拉满了', '2026-12-21 19:44:25'),
(190, 15, 24, 9, '第一脚 kick 进来的瞬态很脆，没被 808 淹掉', '2026-12-21 21:44:25'),
(191, 15, 28, 12, '踩镲这个三连音编排听得我直点头', '2026-12-21 22:44:25'),
(192, 15, 23, 15, '人声低频切得很干净，耳机里位置稳', '2026-12-21 23:44:25'),
(193, 15, 5, 17, '这里停顿半拍再进副歌真绝', '2026-12-22 00:44:25'),
(194, 15, 31, 22, '凌晨两点戴着监听循环第五遍了', '2026-12-22 02:44:25'),
(195, 15, 25, 25, '这段 bass slide 从右耳滑到左耳太狠了', '2026-12-22 03:44:25'),
(196, 15, 10, 28, '适合放进夜场热身 set 里', '2026-12-22 05:44:25'),
(197, 15, 29, 34, '军鼓加了一点点短混响刚好撑起空间', '2026-12-22 06:44:25'),
(198, 15, 33, 37, 'sub 低音在车载音响里估计要震飞', '2026-12-22 07:44:25'),
(199, 15, 8, 40, '第二段鼓组抽掉两拍呼吸感一下就出来了', '2026-12-22 08:44:25'),
(200, 15, 32, 42, '整体混音保留了点粗糙颗粒感，很对胃口', '2026-12-22 09:44:25'),
(201, 15, 27, 46, '尾段这个反转采样太有地下味了', '2026-12-22 10:44:25'),
(202, 15, 34, 49, '要是把母带响度再稍微压紧 0.5dB 就炸了', '2026-12-22 12:44:25'),
(203, 15, 35, 51, '这一句情绪收得刚刚好，鸡皮疙瘩起来了', '2026-12-22 13:44:25'),
(204, 15, 30, 56, '结尾收得干脆，切回第一遍衔接无缝', '2026-12-22 15:14:25'),
(205, 15, 7, NULL, '求个 drum kit 思路，军鼓太贴了', '2026-12-22 15:54:25'),
(206, 15, 9, NULL, '封面和这首歌冷调质感绝配', '2026-12-22 16:22:25');

-- 7. 补充私信会话（5 条）
INSERT IGNORE INTO conversation (id, user_a, user_b, last_message_at, created_at) VALUES
(1, 3, 17, '2026-12-22 15:04:36', '2026-12-20 11:12:21'),
(2, 1, 17, '2026-12-22 09:12:21', '2026-12-19 11:12:21'),
(3, 2, 17, '2026-12-21 11:12:21', '2026-12-18 11:12:21'),
(4, 6, 17, '2026-12-20 11:12:21', '2026-12-17 11:12:21'),
(5, 17, 26, '2026-12-19 11:12:21', '2026-12-16 11:12:21');

-- 8. 补充私信演示消息（14 条，跳过本地测试上传消息 19~22）
INSERT IGNORE INTO direct_message (id, conversation_id, sender_id, content, msg_type, media_url, track_id, is_read, created_at) VALUES
(1, 1, 17, '刚听完 RED OIL & ICE，0:42 那一下 808 挺狠的', 'text', NULL, NULL, 1, '2026-12-22 10:22:21'),
(2, 1, 3, '谢了！那段我特意挂了点磁带饱和，留了点毛边', 'text', NULL, NULL, 1, '2026-12-22 10:26:21'),
(3, 1, 17, '副歌人声要不要再往后退 1dB？我用耳机听有点贴脸', 'text', NULL, NULL, 1, '2026-12-22 10:40:21'),
(4, 1, 3, '有道理，晚上我回棚里重导出一个 v3 发你听', 'text', NULL, NULL, 1, '2026-12-22 11:02:21'),
(5, 1, 3, '对了你最近有空来录一段 8 bars 吗？', 'text', NULL, NULL, 1, '2026-12-22 11:04:21'),
(6, 2, 1, 'LAST TRAIN 2 NOWHERE 的分轨我整理好了', 'text', NULL, NULL, 1, '2026-12-22 08:12:21'),
(7, 2, 1, '军鼓你喜欢干一点还是带点房间混响？', 'text', NULL, NULL, 1, '2026-12-22 09:12:21'),
(8, 3, 2, '上周末收了一盘 90 年代废磁带，底噪绝了', 'text', NULL, NULL, 1, '2026-12-21 09:12:21'),
(9, 3, 17, '采样包做好了记得丢插件库！', 'text', NULL, NULL, 1, '2026-12-21 10:12:21'),
(10, 3, 2, '放心，这周末整理完就传', 'text', NULL, NULL, 1, '2026-12-21 11:12:21'),
(11, 4, 6, 'NOCTURNE 04 那个滑动 808 你觉得滑得太急吗', 'text', NULL, NULL, 1, '2026-12-20 10:12:21'),
(12, 4, 17, '刚刚好，配三连音踩镲挺凶的', 'text', NULL, NULL, 1, '2026-12-20 11:12:21'),
(13, 5, 17, 'DEAD LIGHTS 的封面在哪做的，太 emo rap 了', 'text', NULL, NULL, 1, '2026-12-19 09:12:21'),
(14, 5, 26, '半夜对着镜子拍的加点闪光和噪点哈哈', 'text', NULL, NULL, 1, '2026-12-19 11:12:21');

-- 9. 若旧本地 H2 库中 cashfans1 已占其他 id（如 12）且无 id=17，自动把演示会话/评论引用对齐到该 id
UPDATE track_comment SET user_id = (SELECT id FROM app_user WHERE handle = 'cashfans1' LIMIT 1)
WHERE user_id = 17 AND NOT EXISTS (SELECT 1 FROM app_user WHERE id = 17) AND EXISTS (SELECT 1 FROM app_user WHERE handle = 'cashfans1');
UPDATE conversation SET user_a = (SELECT id FROM app_user WHERE handle = 'cashfans1' LIMIT 1)
WHERE user_a = 17 AND NOT EXISTS (SELECT 1 FROM app_user WHERE id = 17) AND EXISTS (SELECT 1 FROM app_user WHERE handle = 'cashfans1');
UPDATE conversation SET user_b = (SELECT id FROM app_user WHERE handle = 'cashfans1' LIMIT 1)
WHERE user_b = 17 AND NOT EXISTS (SELECT 1 FROM app_user WHERE id = 17) AND EXISTS (SELECT 1 FROM app_user WHERE handle = 'cashfans1');
UPDATE direct_message SET sender_id = (SELECT id FROM app_user WHERE handle = 'cashfans1' LIMIT 1)
WHERE sender_id = 17 AND NOT EXISTS (SELECT 1 FROM app_user WHERE id = 17) AND EXISTS (SELECT 1 FROM app_user WHERE handle = 'cashfans1');
