-- auto-split from mysql-init-all.sql
-- module db: springboot_mybatis_batch
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `springboot_mybatis_batch` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS springboot_mybatis_batch.`table_data`;
CREATE TABLE IF NOT EXISTS springboot_mybatis_batch.`table_data` (
    `id`          BIGINT(20) UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `create_time` BIGINT(20) UNSIGNED NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;
