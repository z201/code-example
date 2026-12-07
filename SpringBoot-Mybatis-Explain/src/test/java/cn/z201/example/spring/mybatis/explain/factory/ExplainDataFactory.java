package cn.z201.example.spring.mybatis.explain.factory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Mybatis-Explain 模块测试数据工厂
 *
 * 职责：清理 account 表 + 构造带唯一 phone_number 的测试记录。
 * 同 account 表结构在 Mybatis-Snowflake 模块也有一份（独立库，独立表）。
 *
 * 目标表：account
 *   id BIGINT PK AUTO_INCREMENT
 *   is_enable BIT(1)
 *   create_time / update_time BIGINT UNSIGNED
 *   phone_number VARCHAR(50) UNIQUE
 *   email / salt_password / salt / usr_name VARCHAR
 */
@Component
public class ExplainDataFactory {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public static final String TABLE = "account";

    /** 构造带唯一 phone_number 的 account 记录并插入 */
    public void insertAccount(String phoneNumber, String email, String userName) {
        String phone = (phoneNumber != null) ? phoneNumber : "138" + UUID.randomUUID().toString().substring(0, 8);
        String mail = (email != null) ? email : UUID.randomUUID().toString().substring(0, 6) + "@test.com";
        String name = (userName != null) ? userName : "user-" + UUID.randomUUID().toString().substring(0, 6);
        long now = System.currentTimeMillis();

        jdbcTemplate.update(
                "INSERT INTO account (is_enable, create_time, update_time, phone_number, email, salt_password, salt, usr_name) " +
                        "VALUES (1, ?, ?, ?, ?, '', '', ?)",
                now, now, phone, mail, name);
    }

    public void insertAccount() {
        insertAccount(null, null, null);
    }

    public void clear() {
        jdbcTemplate.execute("DELETE FROM account");
        jdbcTemplate.execute("ALTER TABLE account AUTO_INCREMENT = 1");
    }

    public int count() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM account", Integer.class);
        return c != null ? c : 0;
    }
}
