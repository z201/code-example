package cn.z201.example.spring.redis.cache.breakdown.factory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Redis-Cache-Breakdown 模块测试数据工厂
 *
 * 职责：清理 person 表 + 构造测试用人物记录。
 * 该模块核心场景是缓存击穿/穿透/雪崩测试，
 * 需要先 DB 查询构造缓存 miss 的场景。
 *
 * 目标表：person
 *   id BIGINT PK AUTO_INCREMENT
 *   full_name VARCHAR(10)
 *   email VARCHAR(50)
 *   telephone_number BIGINT(11)
 *   sex BIT(1)
 *   birth_date TIMESTAMP
 *   identity_card_number BIGINT(18)
 */
@Component
public class CacheBreakdownDataFactory {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public static final String TABLE = "person";

    public void insertPerson() {
        String name = "张三" + UUID.randomUUID().toString().substring(0, 4);
        String email = UUID.randomUUID().toString().substring(0, 8) + "@test.com";
        long phone = 13800000000L + (Math.abs(UUID.randomUUID().getMostSignificantBits()) % 100000000L);
        long idCard = 110101199001010000L + (Math.abs(UUID.randomUUID().getMostSignificantBits()) % 99999999L);

        jdbcTemplate.update(
                "INSERT INTO person (full_name, email, telephone_number, sex, identity_card_number) " +
                        "VALUES (?, ?, ?, 0, ?)",
                name, email, phone, idCard);
    }

    public void clear() {
        jdbcTemplate.execute("DELETE FROM person");
    }

    public int count() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM person", Integer.class);
        return c != null ? c : 0;
    }
}
