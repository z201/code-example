-- ============================================================
-- SpringBoot-Transaction · Database Schema
-- 支持 MySQL + PostgreSQL（init SQL 风格统一）
--
-- 表结构：
--   t_order       — 订单主表（演示 REQUIRED / REQUIRES_NEW / NESTED 传播）
--   t_order_item  — 订单明细（一对多）
--
-- 执行方式：
--   1. Spring Boot 启动时自动执行（spring.datasource.schema 配置）
--   2. 手动：mysql -u root example_transaction < schema.sql
--   3. 手动：psql example_transaction < schema.sql
-- ============================================================

-- ── 清理已存在的表（防止重复执行报错） ──
DROP TABLE IF EXISTS t_order_item;
DROP TABLE IF EXISTS t_order;

-- ── MySQL: AUTO_INCREMENT  PG: SERIAL ──
-- 两者都支持的写法：直接给 id 默认值 + 插入时不传 id

CREATE TABLE t_order (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    order_no      VARCHAR(64)  NOT NULL UNIQUE,
    total_amount  DECIMAL(12,2) NOT NULL DEFAULT 0,
    status        VARCHAR(16)  NOT NULL DEFAULT 'CREATED',
    create_time   BIGINT       NOT NULL,
    PRIMARY KEY (id)
);
-- PG 兼容：如果 PG 执行报 AUTO_INCREMENT 错，替换为：
-- CREATE TABLE t_order (
--     id            BIGSERIAL    PRIMARY KEY,
--     order_no      VARCHAR(64)  NOT NULL UNIQUE,
--     total_amount  DECIMAL(12,2) NOT NULL DEFAULT 0,
--     status        VARCHAR(16)  NOT NULL DEFAULT 'CREATED',
--     create_time   BIGINT       NOT NULL
-- );

CREATE TABLE t_order_item (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    order_id    BIGINT       NOT NULL,
    product_name VARCHAR(128) NOT NULL,
    quantity    INT          NOT NULL,
    price       DECIMAL(12,2) NOT NULL,
    PRIMARY KEY (id),
    INDEX idx_order_id (order_id)
);
-- PG 兼容：
-- CREATE TABLE t_order_item (
--     id          BIGSERIAL    PRIMARY KEY,
--     order_id    BIGINT       NOT NULL REFERENCES t_order(id),
--     product_name VARCHAR(128) NOT NULL,
--     quantity    INT          NOT NULL,
--     price       DECIMAL(12,2) NOT NULL
-- );

-- ── 验证：两张表结构 ──
-- DESC t_order;
-- DESC t_order_item;
