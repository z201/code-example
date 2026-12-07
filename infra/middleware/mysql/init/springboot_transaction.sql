-- SpringBoot-Transaction module — MySQL init
-- auto-generated for run-integration.sh Step 2.5
-- module db: springboot_transaction
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `springboot_transaction` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS springboot_transaction.`t_order_item`;
DROP TABLE IF EXISTS springboot_transaction.`t_order`;

CREATE TABLE IF NOT EXISTS springboot_transaction.`t_order` (
    `id`            BIGINT(20) UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '订单ID',
    `order_no`      VARCHAR(64)        NOT NULL                COMMENT '订单号(业务唯一标识)',
    `total_amount`  DECIMAL(12,2)      NOT NULL DEFAULT 0      COMMENT '订单总金额',
    `status`        VARCHAR(16)        NOT NULL DEFAULT 'CREATED' COMMENT '订单状态: CREATED/PAID/CANCELLED',
    `create_time`   BIGINT(20) UNSIGNED NOT NULL                COMMENT '创建时间戳',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单主表 — 演示 @Transactional 传播行为';

CREATE TABLE IF NOT EXISTS springboot_transaction.`t_order_item` (
    `id`           BIGINT(20) UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '明细ID',
    `order_id`     BIGINT(20) UNSIGNED NOT NULL                COMMENT '关联订单ID',
    `product_name` VARCHAR(128)       NOT NULL                COMMENT '商品名',
    `quantity`     INT(11)            NOT NULL                COMMENT '数量',
    `price`        DECIMAL(12,2)      NOT NULL                COMMENT '单价',
    PRIMARY KEY (`id`),
    KEY `idx_order_id` (`order_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单明细 — 一对多，用于演示 REQUIRED/REQUIRES_NEW/NESTED/NOT_SUPPORTED 传播';

SET FOREIGN_KEY_CHECKS = 1;
