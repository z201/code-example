-- ============================================================
-- code-example 集成测试临时栈 — MySQL 全量 init SQL
-- 由 Docker-Compose-Mysql/docker-config/mysql/init/*.sql 合并而来
--
-- 使用方式：
--   挂载到 MySQL 镜像的 /docker-entrypoint-initdb.d/
--   仅在数据目录为空时执行（run-integration.sh down -v 后每次都是全新）
--
-- 覆盖模块（7 个，按字母序）：
--   distributed_lock_mysql      → SpringBoot-Distributed-Lock-Mysql
--   docker_dynamic_data         → SpringBoot-Dynamic-Data-Source
--   docker_mybatis_audit       → SpringBoot-Mybatis-Audit
--   docker_mybatis_batch       → SpringBoot-Mybatis-Batch
--   docker_mybatis_explain     → SpringBoot-Mybatis-Explain
--   docker_mybatis_snowflake   → SpringBoot-Mybatis-Snowflake
--   redis_cache_breakdown      → SpringBoot-Redis-Cache-Breakdown
--
-- 不覆盖（Mock 测试，不需要真实表）：
--   docker_app                 → SpringBoot-Mysql-Redis
--   spring_test_mock           → SpringBoot-Test-Mock
-- ============================================================

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ── 1. distributed_lock_mysql ──
CREATE DATABASE IF NOT EXISTS `distributed_lock_mysql` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS distributed_lock_mysql.`distributed_lock`;
CREATE TABLE distributed_lock_mysql.`distributed_lock` (
    `lock_id`   VARCHAR(50) NOT NULL COMMENT '锁唯一标识',
    `lock_value` VARCHAR(50) NOT NULL COMMENT '锁内容,区分是谁上的锁',
    `create_time` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`lock_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ── 2. redis_cache_breakdown ──
CREATE DATABASE IF NOT EXISTS `redis_cache_breakdown` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS redis_cache_breakdown.`person`;
CREATE TABLE redis_cache_breakdown.`person` (
    `id`                  BIGINT(20) UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `full_name`           VARCHAR(10) NOT NULL COMMENT '全名',
    `email`               VARCHAR(50) NOT NULL COMMENT '邮箱',
    `telephone_number`    BIGINT(11) UNSIGNED NOT NULL COMMENT '手机号',
    `sex`                 BIT(1) NOT NULL DEFAULT b'0' COMMENT '性别',
    `birth_date`          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '出生日期',
    `identity_card_number` BIGINT(18) UNSIGNED NOT NULL COMMENT '身份证号',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ── 3. docker_dynamic_data ──
CREATE DATABASE IF NOT EXISTS `dynamic_data_source` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS dynamic_data_source.`tenant_info`;
CREATE TABLE dynamic_data_source.`tenant_info` (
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
CREATE UNIQUE INDEX tenant_id_unique ON dynamic_data_source.`tenant_info` (tenant_id);
CREATE UNIQUE INDEX tenant_name_unique ON dynamic_data_source.`tenant_info` (tenant_name);

-- ── 4. docker_mybatis_audit ──
CREATE DATABASE IF NOT EXISTS `mybatis_audit` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS mybatis_audit.`biz_audit_log`;
CREATE TABLE IF NOT EXISTS mybatis_audit.`biz_audit_log` (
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

DROP TABLE IF EXISTS mybatis_audit.`operation_log`;
CREATE TABLE IF NOT EXISTS mybatis_audit.`operation_log` (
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

DROP TABLE IF EXISTS mybatis_audit.`data_change_log`;
CREATE TABLE IF NOT EXISTS mybatis_audit.`data_change_log` (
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

-- ── 5. docker_mybatis_batch ──
CREATE DATABASE IF NOT EXISTS `mybatis_batch` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS mybatis_batch.`table_data`;
CREATE TABLE IF NOT EXISTS mybatis_batch.`table_data` (
    `id`          BIGINT(20) UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
    `create_time` BIGINT(20) UNSIGNED NOT NULL COMMENT '创建时间',
    PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- ── 6. docker_mybatis_explain ──
CREATE DATABASE IF NOT EXISTS `mybatis_explain` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS mybatis_explain.`account`;
CREATE TABLE IF NOT EXISTS mybatis_explain.`account` (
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

-- ── 7. docker_mybatis_snowflake ──
CREATE DATABASE IF NOT EXISTS `mybatis_snowflake` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS mybatis_snowflake.`account`;
CREATE TABLE IF NOT EXISTS mybatis_snowflake.`account` (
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

-- ── 8. docker_mysql_redis ──
-- 该模块只跑 SHOW DATABASES / SELECT VERSION()，不需要业务表，建空库即可
CREATE DATABASE IF NOT EXISTS `docker_mysql_redis` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

SET FOREIGN_KEY_CHECKS = 1;
