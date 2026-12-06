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
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Mysql-Redis 集成测试
 *
 * 前置条件：MySQL + Redis 中间件可达
 * 运行方式：
 *   run-integration.sh --module SpringBoot-Mysql-Redis
 *   （自动起 MySQL + Redis 临时栈 + failsafe 跑这个类）
 *
 * 纯 mvn 跑（本地无中间件）：会被 gate() 自动 skip（Assumptions.assumeFalse）
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
public class SpringBootMysqlRedisIntegrationTCase {

    /**
     * 门禁：MySQL + Redis 双端口可达性检测
     * 不可达 → 整个测试类 skip（Assumptions.assumeFalse）
     * 可达 → 继续执行测试
     */
    @BeforeAll
    static void gate() {
        String mysqlHost = System.getProperty("mysql.host", System.getenv().getOrDefault("MYSQL_HOST", "127.0.0.1"));
        int mysqlPort = Integer.parseInt(System.getProperty("mysql.port", "3306"));
        String redisHost = System.getProperty("spring.redis.host", System.getenv().getOrDefault("REDIS_HOST", "127.0.0.1"));
        int redisPort = Integer.parseInt(System.getProperty("spring.redis.port", "6379"));

        log.info("🔒 门禁检测 MySQL: {}:{} + Redis: {}:{}", mysqlHost, mysqlPort, redisHost, redisPort);

        boolean mysqlOk = checkPort(mysqlHost, mysqlPort);
        boolean redisOk = checkPort(redisHost, redisPort);

        if (!mysqlOk || !redisOk) {
            String missing = (!mysqlOk ? "MySQL " : "") + (!redisOk ? "Redis" : "");
            log.warn("⚠️  门禁跳过: {} 不可达 — {}", missing,
                mysqlOk ? "MySQL OK" : "MySQL FAIL, " + (redisOk ? "Redis OK" : "Redis FAIL"));
            Assumptions.assumeFalse(true, "门禁跳过: " + missing + " 不可达");
        }
        log.info("✅ MySQL + Redis 都可达，门禁通过");
    }

    private static boolean checkPort(String host, int port) {
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 3000);
            return true;
        } catch (Exception e) {
            return false;
        }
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
