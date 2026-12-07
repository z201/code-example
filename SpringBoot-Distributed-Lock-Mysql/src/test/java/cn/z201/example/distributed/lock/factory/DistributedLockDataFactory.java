package cn.z201.example.distributed.lock.factory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Distributed-Lock 模块测试数据工厂
 *
 * 职责：
 *   1. 构造内存请求对象（供 L1 UnitTest / L2 ContainerTCase 使用）
 *   2. INSERT 到真 DB（供 L3 MiddlewareTCase 使用）
 *   3. 清理残留数据（供 @BeforeEach / @AfterEach 使用）
 *
 * 设计原则：
 *   - 所有参数可选（null → 自动生成 UUID / 默认值）
 *   - clear() 无返回值、幂等、不会因表不存在而抛异常
 *
 * 目标表：distributed_lock
 *   lock_id VARCHAR(50) PK
 *   lock_value VARCHAR(50)
 *   create_time / update_time TIMESTAMP
 */
@Component
public class DistributedLockDataFactory {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 目标表名 */
    public static final String TABLE = "distributed_lock";

    // ──────────────────────────────────────────────────────
    //  内存对象（L1 / L2 用，不需要 DB）
    // ──────────────────────────────────────────────────────

    public String buildLockId() {
        return "lock-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public String buildLockId(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    public String buildLockValue() {
        return UUID.randomUUID().toString();
    }

    // ──────────────────────────────────────────────────────
    //  持久化（L3 用，需要真 DB）
    // ──────────────────────────────────────────────────────

    /**
     * 插入一条锁记录
     * @param lockId  锁 ID，null → 自动生成
     * @param lockValue 锁持有者值，null → 自动生成
     */
    public void insert(String lockId, String lockValue) {
        String id = (lockId != null) ? lockId : buildLockId();
        String val = (lockValue != null) ? lockValue : buildLockValue();
        jdbcTemplate.update(
                "INSERT INTO distributed_lock (lock_id, lock_value, create_time, update_time) " +
                        "VALUES (?, ?, NOW(), NOW())",
                id, val);
    }

    public void insert() {
        insert(null, null);
    }

    // ──────────────────────────────────────────────────────
    //  清理（@BeforeEach / @AfterEach 用）
    // ──────────────────────────────────────────────────────

    public void clear() {
        jdbcTemplate.execute("DELETE FROM distributed_lock");
    }

    public int count() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM distributed_lock", Integer.class);
        return c != null ? c : 0;
    }
}
