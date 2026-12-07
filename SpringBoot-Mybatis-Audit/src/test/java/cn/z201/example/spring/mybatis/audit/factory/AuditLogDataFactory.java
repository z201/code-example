package cn.z201.example.spring.mybatis.audit.factory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Mybatis-Audit 模块测试数据工厂
 *
 * 职责：清理 biz_audit_log / operation_log / data_change_log 三张表。
 * 审计模块的 L3 测试主要验证 MyBatis @Aspect 切面自动写入审计日志，
 * 不需要手动 insert 测试数据。
 *
 * 目标表：
 *   biz_audit_log — 切面自动写入的业务审计日志
 *   operation_log — 操作日志
 *   data_change_log — 数据变更日志
 */
@Component
public class AuditLogDataFactory {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    /** 全部三张业务表名 */
    public static final String[] TABLES = {
            "biz_audit_log", "operation_log", "data_change_log"
    };

    /** 单表清理 */
    public void clearBizAuditLog() {
        jdbcTemplate.execute("DELETE FROM biz_audit_log");
    }

    public void clearOperationLog() {
        jdbcTemplate.execute("DELETE FROM operation_log");
    }

    public void clearDataChangeLog() {
        jdbcTemplate.execute("DELETE FROM data_change_log");
    }

    /** 全表清理（供 @BeforeEach 一次清空所有审计日志表） */
    public void clear() {
        for (String table : TABLES) {
            try {
                jdbcTemplate.execute("DELETE FROM " + table);
            } catch (Exception ignored) {
                // 表不存在时忽略（兼容 init SQL 未执行的场景）
            }
        }
    }

    /** 验证切面是否写入了审计日志 */
    public int countBizAuditLog() {
        Integer c = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM biz_audit_log", Integer.class);
        return c != null ? c : 0;
    }
}
