package cn.z201.example.spring.redis.bloom;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redis Bloom Filter 集成测试
 *
 * 覆盖：init → add → exists 三件套
 * 关键断言：已 add 的 key exists 返回 true（100% 必须命中）
 *          未 add 的 key exists 允许 false positive（Bloom 特性）
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootRedisBloomIntegrationTCase {

    @BeforeAll
    static void gate() {
        String host = System.getProperty("redis.host", System.getenv().getOrDefault("REDIS_HOST", "127.0.0.1"));
        int port = Integer.parseInt(System.getProperty("redis.port", "6379"));
        log.info("🔒 门禁检测 Redis 可达性: {}:{}", host, port);
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 3000);
            log.info("✅ Redis 可达，门禁通过");
        } catch (Exception e) {
            log.warn("⚠️  门禁跳过: Redis 不可达 - {}", e.getMessage());
            Assumptions.assumeFalse(true, "门禁跳过: Redis 不可达 - " + e.getMessage());
        }
    }

    @Autowired
    BloomTool bloomTool;

    @Autowired
    RedisTemplate<String, String> redisTemplate;

    @BeforeEach
    void cleanup() {
        Set<String> keys = redisTemplate.keys("*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    // ── Test 1: init → add(10) → exists(已加的应全命中) ──

    @Test
    @Order(1)
    void bloomFilter_addThenExists_allAddedShouldBeFound() {
        String key = "bf:tc:init";
        Boolean initResult = bloomTool.init(key, "0.001", "10000000");
        assertNotNull(initResult, "bloomFilter.init 应返回 Boolean");

        // add 10 个值
        List<String> added = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String val = "user-" + i;
            Boolean addResult = bloomTool.add(key, val);
            assertNotNull(addResult, "bloomFilter.add 应返回 Boolean");
            added.add(val);
        }

        // exists 应 100% 命中（Bloom Filter 已 add 的不会漏）
        int hitCount = 0;
        for (String val : added) {
            if (Boolean.TRUE.equals(bloomTool.exists(key, val))) {
                hitCount++;
            }
        }
        assertEquals(10, hitCount,
            "已 add 的 10 个值 exists 应全部命中 — 实际命中: " + hitCount);
        log.info("✅ Bloom Filter add→exists: 10/10 命中");
    }

    // ── Test 2: 未 add 的 key exists 结果允许 false positive（Bloom 特性） ──

    @Test
    @Order(2)
    void bloomFilter_existsNeverAdded_allowFalsePositive() {
        String key = "bf:tc:never";
        bloomTool.init(key, "0.001", "10000000");

        // 从未 add 过的值
        Boolean exists = bloomTool.exists(key, "never-added-user");
        // Bloom Filter: false negative 不可能，false positive 可能
        // 所以 exists 可以是 true 或 false，但不会抛异常
        assertNotNull(exists, "bloomFilter.exists 应返回 Boolean（不抛异常）");
        log.info("✅ Bloom Filter exists 未添加: {}", exists);
    }
}
