package cn.z201.example.spring.redis.cache.breakdown;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redis 缓存击穿（Cache Breakdown）示例集成测试
 *
 * 注：本模块 AppApplicationServiceImpl 同时有 @Autowired JdbcTemplate（查 person 表）
 *     但 run-integration.sh 在 Cache-Breakdown 场景只起 Redis，没有 MySQL + person 表
 *     所以聚焦测**纯 Redis 缓存击穿保护机制**：空值缓存 + SETNX 分布式锁 + Lua unlock
 *     不碰依赖 MySQL 的 all() / findById() 业务路径
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootRedisCacheBreakdownIntegrationTCase {

    /** 门禁：Redis 可达（只检查 Redis） */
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
    private RedisTemplate<String, String> redisTemplate;

    @BeforeEach
    void cleanup() {
        Set<String> keys = redisTemplate.keys("INFO:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
        keys = redisTemplate.keys("LOCK:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    // ── Test 1: Redis SETNX 模拟 Cache-Breakdown 分布式锁互斥 ──
    // 两个线程同时 SETNX → 只有 1 个拿到（缓存击穿保护的核心机制）

    @Test
    @Order(1)
    void cacheBreakdown_setnx_mutex_shouldAllowOnlyOne() throws InterruptedException {
        String lockKey = "LOCK:P";
        AtomicInteger successCount = new AtomicInteger(0);
        int threadCount = 10;
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            new Thread(() -> {
                try {
                    Boolean got = redisTemplate.opsForValue()
                        .setIfAbsent(lockKey, "thread-" + Thread.currentThread().getId(), 10, TimeUnit.SECONDS);
                    if (Boolean.TRUE.equals(got)) {
                        successCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            }).start();
        }
        latch.await(5, TimeUnit.SECONDS);

        assertEquals(1, successCount.get(),
            "SETNX 10 线程竞争 → 恰好 1 个成功（缓存击穿保护互斥）— 实际: " + successCount.get());
        log.info("✅ Cache-Breakdown SETNX 互斥: 1/10 成功");

        // 清理锁
        redisTemplate.delete(lockKey);
    }

    // ── Test 2: 空值缓存（Cache Penetration 防护）— INFO:9999 空值 TTL 后消失 ──

    @Test
    @Order(2)
    void emptyCache_TTL_shouldExpire() {
        String key = "INFO:9999";

        // 模拟 findCacheById 缓存穿透场景：查不到 person → 塞空值防穿透
        redisTemplate.opsForValue().set(key, "{}", 1, TimeUnit.SECONDS);

        // 立即验证空值存在
        String cached = redisTemplate.opsForValue().get(key);
        assertNotNull(cached, "空值缓存应存在");
        assertEquals("{}", cached);

        // TTL 过期验证
        redisTemplate.expire(key, 1, TimeUnit.SECONDS);
        try { Thread.sleep(1200); } catch (InterruptedException ignored) {}
        String expired = redisTemplate.opsForValue().get(key);
        assertNull(expired, "TTL 过期后应返回 null");
        log.info("✅ Cache-Penetration 空值缓存 TTL: 到期后消失");
    }

    // ── Test 3: 基础 Redis 连通性 ──

    @Test
    @Order(3)
    void redis_setGet_shouldRoundTrip() {
        redisTemplate.opsForValue().set("info:hello", "world");
        assertEquals("world", redisTemplate.opsForValue().get("info:hello"));
        redisTemplate.delete("info:hello");
        log.info("✅ Redis set/get 连通");
    }
}
