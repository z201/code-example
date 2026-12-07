-- auto-split from mysql-init-all.sql
-- module db: springboot_mybatis_snowflake
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `springboot_mybatis_snowflake` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS springboot_mybatis_snowflake.`account`;
CREATE TABLE IF NOT EXISTS springboot_mybatis_snowflake.`account` (
    `id`            BIGINT(20) UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `is_enable`     BIT(1) NOT NULL DEFAULT b'1' COMMENT '数据是否有效',
    `create_time`   BIGINT(20) UNSIGNED NOT NULL COMMENT '创建时间',
    `update_time`   BIGINT(20) UNSIGNED NOT NULL COMMENT '更新时间',
    `phone_number`  VARCHAR(50) DEFAULT '' COMMENT '手机号',
    `email`         VARCHAR(50) DEFAULT '' COMMENT '邮箱',
    `salt_password` VARCHAR(225) DEFAULT '' COMMENT '加盐后密码',
    `salt`          VARCHAR(225) DEFAULT '' COMMENT '盐',
    `usr_name`      VARCHAR(100) DEFAULT '' COMMENT '用户名称',
    PRIMARY KEY (`id`),
    UNIQUE KEY `phone_nuique` (`phone_number`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;
