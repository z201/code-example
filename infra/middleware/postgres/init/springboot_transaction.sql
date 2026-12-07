-- SpringBoot-Transaction module — PostgreSQL init
-- auto-generated for run-integration.sh Step 2.5 (DB_TYPE=postgres)
-- module db: springboot_transaction
-- ⚠️ run-integration.sh 会先 CREATE DATABASE，本 SQL 只建表
-- ⚠️ 故意不加外键约束：事务测试 REQUIRES_NEW 场景下，内部独立事务看不到
--    外层未提交的 order 记录，PG 外键约束会阻止正常的事务隔离行为

DROP TABLE IF EXISTS t_order_item CASCADE;
DROP TABLE IF EXISTS t_order CASCADE;

CREATE TABLE t_order (
    id            BIGSERIAL PRIMARY KEY,
    order_no      VARCHAR(64)  NOT NULL UNIQUE,
    total_amount  DECIMAL(12,2) NOT NULL DEFAULT 0,
    status        VARCHAR(16)  NOT NULL DEFAULT 'CREATED',
    create_time   BIGINT       NOT NULL
);

-- 注意：故意省略 REFERENCES t_order(id) 外键约束（见文件头注释）
CREATE TABLE t_order_item (
    id           BIGSERIAL PRIMARY KEY,
    order_id     BIGINT       NOT NULL,
    product_name VARCHAR(128) NOT NULL,
    quantity     INT          NOT NULL,
    price        DECIMAL(12,2) NOT NULL
);

CREATE INDEX idx_order_item_order_id ON t_order_item(order_id);
