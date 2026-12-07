-- auto-split from mysql-init-all.sql
-- module db: springboot_distributed_lock_mysql
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

CREATE DATABASE IF NOT EXISTS `springboot_distributed_lock_mysql` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
DROP TABLE IF EXISTS springboot_distributed_lock_mysql.`distributed_lock`;
CREATE TABLE springboot_distributed_lock_mysql.`distributed_lock` (
    `lock_id`   VARCHAR(50) NOT NULL COMMENT '锁唯一标识',
    `lock_value` VARCHAR(50) NOT NULL COMMENT '锁内容,区分是谁上的锁',
    `create_time` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `update_time` TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`lock_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
SET FOREIGN_KEY_CHECKS = 1;
