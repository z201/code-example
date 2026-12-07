package cn.z201.example.docker;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.Properties;

import cn.z201.example.test.support.BaseMiddlewareTCase;
import cn.z201.example.test.support.Middleware;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Mysql-Redis 集成测试
 *
 * 前置条件：DB + Redis 中间件可达
 * 运行方式：
 *   run-integration.sh --module SpringBoot-Mysql-Redis
 *   （自动起 DB + Redis 临时栈 + failsafe 跑这个类）
 *
 * 纯 mvn 跑（本地无中间件）：会被 gate() 自动 skip（Assumptions.assumeFalse）
 */
@Slf4j
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
public class SpringBootMysqlRedisMiddlewareTCase extends BaseMiddlewareTCase {

    /**
     * 门禁：DB + Redis 双端口可达性检测
     * verify() 不可达 → 整个测试类 skip（Assumptions.assumeFalse）
     */
    @BeforeAll
    static void gate() {
        verify(Middleware.MYSQL, Middleware.REDIS);
    }

    // ── Bean 注入 ──

    @Autowired
    JdbcTemplate jdbcTemplate;

    @Autowired
    RedisConnectionFactory redisConnectionFactory;

    // ── 测试用例 ──

    @Test
    void database_selectOne_shouldReturnOne() {
        // DB 无关的连通性验证：SELECT 1 在 MySQL/PostgreSQL/Oracle/SQL Server 都能跑
        Integer result = jdbcTemplate.queryForObject("SELECT 1", Integer.class);
        assertEquals(Integer.valueOf(1), result, "SELECT 1 应返回 1 — 确认 JDBC 连接 + SQL 执行可用");
        log.info("✅ DB 连通性验证: SELECT 1 = {}", result);
    }

    @Test
    void database_version_shouldBeQueryable() {
        // DB 无关的版本断言：不同 DB 版本字符串格式完全不同，只验证能返回非空
        String version = jdbcTemplate.queryForObject("SELECT VERSION()", String.class);
        assertNotNull(version, "SELECT VERSION() 不应返回 null");
        assertFalse(version.isEmpty(), "数据库版本字符串不应为空");
        log.info("✅ DB 版本: {}", version);
    }

    @Test
    void redis_info_shouldReturnProperties() {
        Properties info;
        try (RedisConnection conn = redisConnectionFactory.getConnection()) {
            info = conn.info();
        }
        assertNotNull(info, "Redis info() 不应返回 null");
        assertTrue(info.containsKey("redis_version"), "info() 应含 redis_version key");
        assertTrue(info.containsKey("connected_clients"), "info() 应含 connected_clients key");
        String version = info.getProperty("redis_version");
        log.info("✅ Redis 版本: {}", version);
    }

    @Test
    void redis_ping_shouldReturnPong() {
        String pong;
        try (RedisConnection conn = redisConnectionFactory.getConnection()) {
            pong = conn.ping();
        }
        assertEquals("PONG", pong, "Redis PING 应返回 PONG");
        log.info("✅ Redis PING → {}", pong);
    }

    @Test
    void redis_setGet_shouldRoundTrip() {
        String key = "integration_tc:" + System.currentTimeMillis();
        String value = "hello-mysql-redis";
        try (RedisConnection conn = redisConnectionFactory.getConnection()) {
            conn.set(key.getBytes(), value.getBytes());
            byte[] back = conn.get(key.getBytes());
            assertNotNull(back, "SET 后 GET 不应返回 null");
            assertEquals(value, new String(back));
            conn.del(key.getBytes());
        }
        log.info("✅ Redis SET/GET 往返成功");
    }
}
