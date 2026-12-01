-- 2026-12-01 发帖视频：post 增加 videos 列（逗号分隔文件名）
-- 前端把图+视频按顺序混合在 images 里传，后端按 /post-videos/ 前缀拆分：
-- 图片落 image/images 列，视频落 videos 列。
ALTER TABLE `post` ADD COLUMN `videos` TEXT NULL AFTER `images`;
