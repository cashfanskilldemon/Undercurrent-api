-- 2026-11-30 发帖多图：post 增加 images 列（逗号分隔文件名），image 保留为首图兼容旧数据
ALTER TABLE `post` ADD COLUMN `images` TEXT NULL AFTER `image`;
