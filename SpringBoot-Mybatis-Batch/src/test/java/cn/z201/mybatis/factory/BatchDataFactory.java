package cn.z201.mybatis.factory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Mybatis-Batch 模块测试数据工厂
 *
 * 职责：批量构造 table_data 表的测试记录。
 * 该模块测试的核心场景是 MyBatis Batch INSERT 性能，
 * 需要一次性写入大量行数据。
 *
 * 目标表：table_data
 *   id BIGINT PK AUTO_INCREMENT
 *   create_time BIGINT UNSIGNED
 */
@Component
public class BatchDataFactory {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    public static final String TABLE = "table_data";

    /**
     * 批量插入 N 条记录
     * @param count 条数，必须 > 0
     */
    public void insertBatch(int count) {
        if (count <= 0) return;
        long now = System.currentTimeMillis();
        for (int i = 0; i < count; i++) {
            jdbcTemplate.update(
                    "INSERT INTO table_data (create_time) VALUES (?)",
                    now + i);
        }
    }

    /** 单条插入 */
    public void insertOne() {
        jdbcTemplate.update(
                "INSERT INTO table_data (create_time) VALUES (?)",
                System.currentTimeMillis());
    }

    public void clear() {
        jdbcTemplate.execute("DELETE FROM table_data");
    }

    public int count() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM table_data", Integer.class);
        return c != null ? c : 0;
    }
}
