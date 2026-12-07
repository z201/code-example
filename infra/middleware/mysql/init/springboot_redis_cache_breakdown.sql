-- auto-split from mysql-init-all.sql
-- module db: springboot_redis_cache_breakdown
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `springboot_redis_cache_breakdown` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS springboot_redis_cache_breakdown.`person`;
CREATE TABLE springboot_redis_cache_breakdown.`person` (
    `id`                  BIGINT(20) UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `full_name`           VARCHAR(10) NOT NULL COMMENT '全名',
    `email`               VARCHAR(50) NOT NULL COMMENT '邮箱',
    `telephone_number`    BIGINT(11) UNSIGNED NOT NULL COMMENT '手机号',
    `sex`                 BIT(1) NOT NULL DEFAULT b'0' COMMENT '性别',
    `birth_date`          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '出生日期',
    `identity_card_number` BIGINT(18) UNSIGNED NOT NULL COMMENT '身份证号',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;
