-- SpringBoot-Mybatis-Snowflake 模块 init SQL（PostgreSQL 版）
-- 与 mybatis_explain.sql 表结构相同（仅主键生成策略不同：Snowflake 主动写 id）

DROP TABLE IF EXISTS account;
CREATE TABLE account (
    id            BIGINT PRIMARY KEY,   -- Snowflake 主动写 id，PG 不需要 IDENTITY
    is_enable     BOOLEAN NOT NULL DEFAULT true,
    create_time   BIGINT NOT NULL,
    update_time   BIGINT NOT NULL,
    phone_number  VARCHAR(50) DEFAULT '',
    email         VARCHAR(50) DEFAULT '',
    salt_password VARCHAR(225) DEFAULT '',
    salt          VARCHAR(225) DEFAULT '',
    usr_name      VARCHAR(100) DEFAULT '',
    CONSTRAINT phone_nuique UNIQUE (phone_number)
);

COMMENT ON TABLE  account               IS 'Snowflake 测试账号表';
COMMENT ON COLUMN account.id           IS '主键（Snowflake 生成）';
COMMENT ON COLUMN account.is_enable    IS '数据是否有效';
COMMENT ON COLUMN account.create_time   IS '创建时间';
COMMENT ON COLUMN account.update_time   IS '更新时间';
COMMENT ON COLUMN account.phone_number  IS '手机号';
COMMENT ON COLUMN account.email         IS '邮箱';
COMMENT ON COLUMN account.salt_password IS '加盐后密码';
COMMENT ON COLUMN account.salt          IS '盐';
COMMENT ON COLUMN account.usr_name     IS '用户名称';
