-- SpringBoot-Redis-Cache-Breakdown 模块 init SQL（PostgreSQL 版）
-- MySQL→PG 转换：
--   ON UPDATE CURRENT_TIMESTAMP (birth_date) → PG trigger
--   BIT(1) b'0' → BOOLEAN false; UNSIGNED → 删; BIGINT(18) → BIGINT
--   反引号 → 删; ENGINE=InnoDB → 删

DROP TABLE IF EXISTS person;
CREATE TABLE person (
    id                   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    full_name            VARCHAR(10) NOT NULL,
    email                VARCHAR(50) NOT NULL,
    telephone_number     BIGINT NOT NULL,
    sex                  BOOLEAN NOT NULL DEFAULT false,
    birth_date           TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    identity_card_number BIGINT NOT NULL
);

-- ⚠️ PG 无 MySQL 的 ON UPDATE CURRENT_TIMESTAMP 自动行为
-- birth_date 自动更新 trigger
CREATE OR REPLACE FUNCTION update_birth_date_trigger()
RETURNS TRIGGER AS $$
BEGIN
    NEW.birth_date = CURRENT_TIMESTAMP;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_person_birth_date
    BEFORE UPDATE ON person
    FOR EACH ROW
    EXECUTE FUNCTION update_birth_date_trigger();

COMMENT ON TABLE  person                    IS '缓存击穿测试人员表';
COMMENT ON COLUMN person.id                IS '主键';
COMMENT ON COLUMN person.full_name         IS '全名';
COMMENT ON COLUMN person.email             IS '邮箱';
COMMENT ON COLUMN person.telephone_number  IS '手机号';
COMMENT ON COLUMN person.sex               IS '性别';
COMMENT ON COLUMN person.birth_date        IS '出生日期（trigger 自动刷新）';
COMMENT ON COLUMN person.identity_card_number IS '身份证号';
