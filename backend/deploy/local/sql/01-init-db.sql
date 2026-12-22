-- ============================================================
-- 本地环境 第 1 步：创建数据库
--   renthousejava_nacos_dev : Nacos 外接数据库（存放配置中心数据）
--   renthousejava_dev       : 脚手架业务数据库
-- 本地直接使用 root 账号连接，不再单独创建 mengdev 用户
-- ============================================================

CREATE DATABASE IF NOT EXISTS `renthousejava_nacos_dev` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
CREATE DATABASE IF NOT EXISTS `renthousejava_dev` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
