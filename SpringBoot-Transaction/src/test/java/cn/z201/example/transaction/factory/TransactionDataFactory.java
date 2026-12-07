package cn.z201.example.transaction.factory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Transaction 模块测试数据工厂
 *
 * 职责：清理 t_order / t_order_item 表（测试前置 + @BeforeEach 统一调用）
 * 独立 factory.clear() 替代手写 DELETE FROM
 */
@Component
public class TransactionDataFactory {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 全表清理（供 @BeforeEach 一次清空） */
    public void clear() {
        jdbcTemplate.execute("DELETE FROM t_order_item");
        jdbcTemplate.execute("DELETE FROM t_order");
    }

    public int countOrder() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_order", Integer.class);
        return c != null ? c : 0;
    }

    public int countOrderItem() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM t_order_item", Integer.class);
        return c != null ? c : 0;
    }
}
