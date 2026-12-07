-- auto-split from mysql-init-all.sql
-- module db: springboot_mysql_redis
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- 该模块只跑 SHOW DATABASES / SELECT VERSION()，不需要业务表，建空库即可
CREATE DATABASE IF NOT EXISTS `springboot_mysql_redis` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
SET FOREIGN_KEY_CHECKS = 1;
