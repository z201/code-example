-- SpringBoot-Mybatis-Audit 模块 init SQL（PostgreSQL 版）
-- MySQL→PG 转换：AUTO_INCREMENT → GENERATED ALWAYS AS IDENTITY; BIT(1) b'1' → BOOLEAN true;
--                 UNSIGNED → 删; DATETIME → TIMESTAMP; ENGINE=InnoDB → 删;
--                 INDEX idx_xxx(col) → 独立 CREATE INDEX; 反引号 → 删

DROP TABLE IF EXISTS biz_audit_log;
CREATE TABLE biz_audit_log (
    id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    is_enable         BOOLEAN NOT NULL DEFAULT true,
    create_time       BIGINT NOT NULL,
    update_time       BIGINT NOT NULL,
    event_type        VARCHAR(100) DEFAULT '',
    event_title       VARCHAR(100) DEFAULT '',
    event_description VARCHAR(100) DEFAULT '',
    event_time        BIGINT NOT NULL,
    op_trace_id       VARCHAR(100) DEFAULT '',
    user_id           BIGINT NOT NULL DEFAULT 0
);

DROP TABLE IF EXISTS operation_log;
CREATE TABLE operation_log (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id      VARCHAR(64) NOT NULL,
    username     VARCHAR(50) NOT NULL,
    operation    VARCHAR(50) NOT NULL,
    method       VARCHAR(200) NOT NULL,
    params       TEXT,
    time         BIGINT NOT NULL,
    ip           VARCHAR(64),
    created_time TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_user_id      ON operation_log(user_id);
CREATE INDEX idx_operation    ON operation_log(operation);
CREATE INDEX idx_created_time ON operation_log(created_time);

DROP TABLE IF EXISTS data_change_log;
CREATE TABLE data_change_log (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    table_name    VARCHAR(50) NOT NULL,
    record_id     VARCHAR(64) NOT NULL,
    change_type   VARCHAR(20) NOT NULL,
    old_value     TEXT,
    new_value     TEXT,
    changed_fields TEXT,
    user_id       VARCHAR(64) NOT NULL,
    created_time  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_table_record ON data_change_log(table_name, record_id);
CREATE INDEX idx_dc_user_id   ON data_change_log(user_id);
CREATE INDEX idx_dc_created   ON data_change_log(created_time);

-- 表/列注释（PG COMMENT ON 独立语法）
COMMENT ON TABLE  biz_audit_log                    IS '业务审计日志';
COMMENT ON COLUMN biz_audit_log.id                IS '主键id';
COMMENT ON COLUMN biz_audit_log.is_enable         IS '数据是否有效';
COMMENT ON COLUMN biz_audit_log.create_time       IS '创建时间';
COMMENT ON COLUMN biz_audit_log.update_time       IS '更新时间';
COMMENT ON COLUMN biz_audit_log.event_type        IS '事件类型';
COMMENT ON COLUMN biz_audit_log.event_title       IS '事件标题';
COMMENT ON COLUMN biz_audit_log.event_description IS '事件描述';
COMMENT ON COLUMN biz_audit_log.event_time        IS '事件时间';
COMMENT ON COLUMN biz_audit_log.op_trace_id       IS '操作标志';
COMMENT ON COLUMN biz_audit_log.user_id           IS '操作用户id';

COMMENT ON TABLE  operation_log                  IS '操作日志';
COMMENT ON COLUMN operation_log.user_id         IS '操作用户ID';
COMMENT ON COLUMN operation_log.username        IS '操作用户名';
COMMENT ON COLUMN operation_log.operation       IS '操作类型';
COMMENT ON COLUMN operation_log.method          IS '请求方法';
COMMENT ON COLUMN operation_log.params          IS '请求参数';
COMMENT ON COLUMN operation_log.time            IS '执行时长(毫秒)';
COMMENT ON COLUMN operation_log.ip              IS 'IP地址';
COMMENT ON COLUMN operation_log.created_time    IS '创建时间';

COMMENT ON TABLE  data_change_log               IS '数据变更日志';
COMMENT ON COLUMN data_change_log.table_name   IS '表名';
COMMENT ON COLUMN data_change_log.record_id    IS '记录ID';
COMMENT ON COLUMN data_change_log.change_type  IS '变更类型(INSERT/UPDATE/DELETE)';
COMMENT ON COLUMN data_change_log.old_value    IS '原始值';
COMMENT ON COLUMN data_change_log.new_value    IS '新值';
COMMENT ON COLUMN data_change_log.changed_fields IS '变更字段';
COMMENT ON COLUMN data_change_log.user_id      IS '操作用户ID';
COMMENT ON COLUMN data_change_log.created_time IS '创建时间';
