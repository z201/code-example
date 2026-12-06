-- SpringBoot-Mybatis-Batch 模块 init SQL（PostgreSQL 版）
-- MySQL→PG 转换：AUTO_INCREMENT → GENERATED ALWAYS AS IDENTITY; UNSIGNED → 删; ENGINE=InnoDB → 删; 反引号 → 删

DROP TABLE IF EXISTS table_data;
CREATE TABLE table_data (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    create_time  BIGINT NOT NULL
);

COMMENT ON TABLE  table_data               IS '批量插入测试表';
COMMENT ON COLUMN table_data.id           IS '主键';
COMMENT ON COLUMN table_data.create_time  IS '创建时间';
