package cn.z201.example.spring.mybatis.snowflake.factory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Mybatis-Snowflake 模块测试数据工厂
 *
 * 职责：清理 account 表。该表结构与 Mybatis-Explain 相同，
 * 但属于独立库 springboot_mybatis_snowflake，故需要独立工厂类避免跨库误用。
 *
 * 该模块核心测试场景是 Snowflake ID 生成器的正确性验证，
 * 测试方法内部通过 SnowflakeDistributeId 直接生成 ID 再 INSERT。
 */
@Component
public class SnowflakeDataFactory {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public static final String TABLE = "account";

    public void clear() {
        jdbcTemplate.execute("DELETE FROM account");
    }

    public int count() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM account", Integer.class);
        return c != null ? c : 0;
    }
}
