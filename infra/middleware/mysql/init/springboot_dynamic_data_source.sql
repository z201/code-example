-- auto-split from mysql-init-all.sql
-- module db: springboot_dynamic_data_source
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `springboot_dynamic_data_source` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS springboot_dynamic_data_source.`tenant_info`;
CREATE TABLE springboot_dynamic_data_source.`tenant_info` (
    `id`                  BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `is_enable`           BIT(1) NOT NULL DEFAULT b'1' COMMENT '数据是否有效 1 有效 0 无效',
    `create_time`         BIGINT(20) UNSIGNED NOT NULL COMMENT '创建时间',
    `update_time`         BIGINT(20) UNSIGNED NOT NULL COMMENT '更新时间',
    `tenant_id`           VARCHAR(255) DEFAULT NULL COMMENT '租户id',
    `tenant_name`         VARCHAR(255) DEFAULT NULL COMMENT '租户名称',
    `datasource_url`      VARCHAR(255) DEFAULT NULL COMMENT '数据源url',
    `datasource_username` VARCHAR(255) DEFAULT NULL COMMENT '数据源用户名',
    `datasource_password` VARCHAR(255) DEFAULT NULL COMMENT '数据源密码',
    `datasource_driver`   VARCHAR(255) DEFAULT NULL COMMENT '数据源驱动',
    `system_account`      VARCHAR(255) DEFAULT NULL COMMENT '系统账号',
    `system_password`     VARCHAR(255) DEFAULT NULL COMMENT '账号密码',
    `system_project`      VARCHAR(255) DEFAULT NULL COMMENT '系统PROJECT',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE UNIQUE INDEX tenant_id_unique ON springboot_dynamic_data_source.`tenant_info` (tenant_id);
CREATE UNIQUE INDEX tenant_name_unique ON springboot_dynamic_data_source.`tenant_info` (tenant_name);
SET FOREIGN_KEY_CHECKS = 1;
