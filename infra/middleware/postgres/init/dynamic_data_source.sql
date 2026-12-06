-- SpringBoot-Dynamic-Data-Source 模块 init SQL（PostgreSQL 版）
-- MySQL→PG 转换：AUTO_INCREMENT → GENERATED ALWAYS AS IDENTITY; BIT(1) b'1' → BOOLEAN true;
--                 UNSIGNED → 删; 反引号 → 删; ENGINE=InnoDB → 删; CREATE UNIQUE INDEX → 保留

DROP TABLE IF EXISTS tenant_info;
CREATE TABLE tenant_info (
    id                  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    is_enable           BOOLEAN NOT NULL DEFAULT true,
    create_time         BIGINT NOT NULL,
    update_time         BIGINT NOT NULL,
    tenant_id           VARCHAR(255) DEFAULT NULL,
    tenant_name         VARCHAR(255) DEFAULT NULL,
    datasource_url      VARCHAR(255) DEFAULT NULL,
    datasource_username VARCHAR(255) DEFAULT NULL,
    datasource_password VARCHAR(255) DEFAULT NULL,
    datasource_driver   VARCHAR(255) DEFAULT NULL,
    system_account      VARCHAR(255) DEFAULT NULL,
    system_password     VARCHAR(255) DEFAULT NULL,
    system_project      VARCHAR(255) DEFAULT NULL
);

CREATE UNIQUE INDEX tenant_id_unique   ON tenant_info (tenant_id);
CREATE UNIQUE INDEX tenant_name_unique ON tenant_info (tenant_name);

COMMENT ON TABLE  tenant_info               IS '租户动态数据源配置';
COMMENT ON COLUMN tenant_info.id           IS '主键id';
COMMENT ON COLUMN tenant_info.is_enable    IS '数据是否有效 1 有效 0 无效';
COMMENT ON COLUMN tenant_info.create_time  IS '创建时间';
COMMENT ON COLUMN tenant_info.update_time  IS '更新时间';
COMMENT ON COLUMN tenant_info.tenant_id    IS '租户id';
COMMENT ON COLUMN tenant_info.tenant_name  IS '租户名称';
COMMENT ON COLUMN tenant_info.datasource_url      IS '数据源url';
COMMENT ON COLUMN tenant_info.datasource_username  IS '数据源用户名';
COMMENT ON COLUMN tenant_info.datasource_password  IS '数据源密码';
COMMENT ON COLUMN tenant_info.datasource_driver    IS '数据源驱动';
COMMENT ON COLUMN tenant_info.system_account       IS '系统账号';
COMMENT ON COLUMN tenant_info.system_password      IS '账号密码';
COMMENT ON COLUMN tenant_info.system_project       IS '系统PROJECT';
