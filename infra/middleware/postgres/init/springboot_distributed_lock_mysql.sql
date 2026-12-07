-- SpringBoot-Distributed-Lock-Mysql 模块 init SQL（PostgreSQL 版）
-- MySQL→PG 转换：
--   ON UPDATE CURRENT_TIMESTAMP → PG 用 trigger 实现（MySQL 自动行为 PG 需手动）
--   其他：反引号 → 删; ENGINE=InnoDB → 删

DROP TABLE IF EXISTS distributed_lock;
CREATE TABLE distributed_lock (
    lock_id     VARCHAR(50) NOT NULL PRIMARY KEY,
    lock_value  VARCHAR(50) NOT NULL,
    create_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ⚠️ PG 无 MySQL 的 ON UPDATE CURRENT_TIMESTAMP 自动行为
-- 这里创建 trigger：任何 UPDATE 都自动刷新 update_time
CREATE OR REPLACE FUNCTION update_update_time_trigger()
RETURNS TRIGGER AS $$
BEGIN
    NEW.update_time = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_distributed_lock_update_time
    BEFORE UPDATE ON distributed_lock
    FOR EACH ROW
    EXECUTE FUNCTION update_update_time_trigger();

COMMENT ON TABLE  distributed_lock               IS '分布式锁表（PG 版）';
COMMENT ON COLUMN distributed_lock.lock_id     IS '锁唯一标识';
COMMENT ON COLUMN distributed_lock.lock_value  IS '锁内容,区分是谁上的锁';
COMMENT ON COLUMN distributed_lock.create_time  IS '创建时间';
COMMENT ON COLUMN distributed_lock.update_time IS '更新时间（trigger 自动刷新）';
