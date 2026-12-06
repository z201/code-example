-- SpringBoot-Mybatis-Explain 模块 init SQL（PostgreSQL 版）
-- MySQL→PG 转换：AUTO_INCREMENT → GENERATED ALWAYS AS IDENTITY; BIT(1) b'1' → BOOLEAN true;
--                 UNSIGNED → 删; ENGINE=InnoDB → 删; UNIQUE KEY name (col) → CONSTRAINT name UNIQUE (col); 反引号 → 删

DROP TABLE IF EXISTS account;
CREATE TABLE account (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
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

COMMENT ON TABLE  account               IS 'Explain 测试账号表';
COMMENT ON COLUMN account.id           IS '主键';
COMMENT ON COLUMN account.is_enable    IS '数据是否有效';
COMMENT ON COLUMN account.create_time   IS '创建时间';
COMMENT ON COLUMN account.update_time   IS '更新时间';
COMMENT ON COLUMN account.phone_number  IS '手机号';
COMMENT ON COLUMN account.email         IS '邮箱';
COMMENT ON COLUMN account.salt_password IS '加盐后密码';
COMMENT ON COLUMN account.salt          IS '盐';
COMMENT ON COLUMN account.usr_name     IS '用户名称';
