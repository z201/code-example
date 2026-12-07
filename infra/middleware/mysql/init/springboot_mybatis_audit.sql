-- auto-split from mysql-init-all.sql
-- module db: springboot_mybatis_audit
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `springboot_mybatis_audit` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS springboot_mybatis_audit.`biz_audit_log`;
CREATE TABLE IF NOT EXISTS springboot_mybatis_audit.`biz_audit_log` (
    `id`               BIGINT(20) NOT NULL AUTO_INCREMENT COMMENT '主键id',
    `is_enable`        BIT(1) NOT NULL DEFAULT b'1' COMMENT '数据是否有效',
    `create_time`      BIGINT(20) UNSIGNED NOT NULL COMMENT '创建时间',
    `update_time`      BIGINT(20) UNSIGNED NOT NULL COMMENT '更新时间',
    `event_type`       VARCHAR(100) DEFAULT '' COMMENT '事件类型',
    `event_title`      VARCHAR(100) DEFAULT '' COMMENT '事件标题',
    `event_description` VARCHAR(100) DEFAULT '' COMMENT '事件描述',
    `event_time`       BIGINT(20) UNSIGNED NOT NULL COMMENT '事件时间',
    `op_trace_id`      VARCHAR(100) DEFAULT '' COMMENT '操作标志',
    `user_id`          BIGINT(20) UNSIGNED NOT NULL DEFAULT 0 COMMENT '操作用户id',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

DROP TABLE IF EXISTS springboot_mybatis_audit.`operation_log`;
CREATE TABLE IF NOT EXISTS springboot_mybatis_audit.`operation_log` (
    `id`          BIGINT PRIMARY KEY AUTO_INCREMENT,
    `user_id`     VARCHAR(64) NOT NULL COMMENT '操作用户ID',
    `username`    VARCHAR(50) NOT NULL COMMENT '操作用户名',
    `operation`   VARCHAR(50) NOT NULL COMMENT '操作类型',
    `method`      VARCHAR(200) NOT NULL COMMENT '请求方法',
    `params`      TEXT COMMENT '请求参数',
    `time`        BIGINT NOT NULL COMMENT '执行时长(毫秒)',
    `ip`          VARCHAR(64) COMMENT 'IP地址',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_user_id(user_id),
    INDEX idx_operation(operation),
    INDEX idx_created_time(created_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

DROP TABLE IF EXISTS springboot_mybatis_audit.`data_change_log`;
CREATE TABLE IF NOT EXISTS springboot_mybatis_audit.`data_change_log` (
    `id`            BIGINT PRIMARY KEY AUTO_INCREMENT,
    `table_name`    VARCHAR(50) NOT NULL COMMENT '表名',
    `record_id`     VARCHAR(64) NOT NULL COMMENT '记录ID',
    `change_type`   VARCHAR(20) NOT NULL COMMENT '变更类型(INSERT/UPDATE/DELETE)',
    `old_value`     TEXT COMMENT '原始值',
    `new_value`     TEXT COMMENT '新值',
    `changed_fields` TEXT COMMENT '变更字段',
    `user_id`       VARCHAR(64) NOT NULL COMMENT '操作用户ID',
    `created_time`  DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    INDEX idx_table_record(table_name, record_id),
    INDEX idx_user_id(user_id),
    INDEX idx_created_time(created_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;
