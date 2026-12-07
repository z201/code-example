package cn.z201.example.spring.dynamic.data.factory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Dynamic-Data-Source 模块测试数据工厂
 *
 * 职责：清理 tenant_info 表 + 构造带唯一 tenant_id/tenant_name 的租户记录。
 * 该模块核心测试场景是动态数据源切换，需要在主库插入租户信息、
 * 在子库执行真实查询来验证路由正确性。
 *
 * 目标表：tenant_info
 *   id BIGINT PK AUTO_INCREMENT
 *   is_enable BIT(1)
 *   tenant_id / tenant_name VARCHAR UNIQUE
 *   datasource_url / username / password / driver VARCHAR
 *   system_account / system_password / system_project VARCHAR
 */
@Component
public class TenantDataFactory {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public static final String TABLE = "tenant_info";

    public void insertTenant(String tenantId, String tenantName) {
        String id = (tenantId != null) ? tenantId : "tenant-" + UUID.randomUUID().toString().substring(0, 8);
        String name = (tenantName != null) ? tenantName : "Tenant-" + UUID.randomUUID().toString().substring(0, 6);
        long now = System.currentTimeMillis();

        jdbcTemplate.update(
                "INSERT INTO tenant_info (is_enable, create_time, update_time, " +
                        "tenant_id, tenant_name, datasource_url, datasource_username, " +
                        "datasource_password, datasource_driver, system_account, " +
                        "system_password, system_project) " +
                        "VALUES (1, ?, ?, ?, ?, '', '', '', '', '', '', '')",
                now, now, id, name);
    }

    public void insertTenant() {
        insertTenant(null, null);
    }

    public void clear() {
        jdbcTemplate.execute("DELETE FROM tenant_info");
    }

    public int count() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM tenant_info", Integer.class);
        return c != null ? c : 0;
    }
}
