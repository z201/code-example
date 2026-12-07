-- SpringBoot-Transaction module — PostgreSQL init
-- auto-generated for run-integration.sh Step 2.5 (DB_TYPE=postgres)
-- module db: example_transaction
-- ⚠️ run-integration.sh 会先 CREATE DATABASE，本 SQL 只建表
SET NAMES utf8mb4;

DROP TABLE IF EXISTS t_order_item CASCADE;
DROP TABLE IF EXISTS t_order CASCADE;

CREATE TABLE t_order (
    id            BIGSERIAL PRIMARY KEY,
    order_no      VARCHAR(64)  NOT NULL UNIQUE,
    total_amount  DECIMAL(12,2) NOT NULL DEFAULT 0,
    status        VARCHAR(16)  NOT NULL DEFAULT 'CREATED',
    create_time   BIGINT       NOT NULL
);

CREATE TABLE t_order_item (
    id           BIGSERIAL PRIMARY KEY,
    order_id     BIGINT       NOT NULL REFERENCES t_order(id),
    product_name VARCHAR(128) NOT NULL,
    quantity     INT          NOT NULL,
    price        DECIMAL(12,2) NOT NULL
);

CREATE INDEX idx_order_item_order_id ON t_order_item(order_id);
