package cn.z201.example.distributed.redis;

import cn.z201.example.distributed.redis.AppApplication;
import cn.z201.example.distributed.redis.DistributedLockRedisTool;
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
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redis 分布式锁集成测试（SETNX + Lua unlock）
 *
 * 核心断言：10 线程抢同一 key → 恰好 1 个 lock 成功
 * 验证 lock/unlock Lua 脚本原子性
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDistributedLockRedisIntegrationTCase {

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
    DistributedLockRedisTool lockTool;

    @Autowired
    RedisTemplate<String, String> redisTemplate;

    @BeforeEach
    void cleanup() {
        // 只清 lock: 前缀的 key，避免影响其他数据
        Set<String> keys = redisTemplate.keys("lock:*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    // ── Test 1: 并发 10 线程抢同一 key → 恰好 1 个 lock 成功 ──

    @Test
    @Order(1)
    void lock_concurrent_shouldAllowOnlyOneWinner() throws InterruptedException {
        String key = "concurrent:" + UUID.randomUUID();
        String value = UUID.randomUUID().toString();
        int threadCount = 10;

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            pool.execute(() -> {
                try {
                    boolean result = lockTool.lock(key, value, 10L);
                    if (result) {
                        successCount.incrementAndGet();
                    } else {
                        failCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await(15, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(1, successCount.get(),
            "10 线程抢同一 key，恰好 1 个 lock 成功 — 实际 success=" + successCount.get());
        assertEquals(9, failCount.get(), "其他 9 个应该失败");
        log.info("✅ Redis 分布式锁互斥: success=1, fail=9（10 线程竞争）");
    }

    // ── Test 2: lock → unlock → relock 闭环 ──

    @Test
    @Order(2)
    void lockUnlockRelock_shouldBeAbleToAcquireAfterRelease() {
        String key = "relock:" + UUID.randomUUID();
        String value = UUID.randomUUID().toString();

        assertTrue(lockTool.lock(key, value, 10L), "第一次 lock 应成功");
        assertFalse(lockTool.lock(key, "other", 1L), "第二次 lock 同一 key 应失败");
        assertTrue(lockTool.unlock(key, value), "unlock 应成功（Lua 原子校验+删除）");
        assertTrue(lockTool.lock(key, value, 10L), "锁释放后 relock 应成功");
        lockTool.unlock(key, value);
        log.info("✅ Redis lock→unlock→relock 闭环: OK");
    }

    // ── Test 3: unlock 错误 value 应被 Lua 脚本拒绝 ──

    @Test
    @Order(3)
    void unlock_wrongValue_shouldFail() {
        String key = "wrong-unlock:" + UUID.randomUUID();
        String value = UUID.randomUUID().toString();

        assertTrue(lockTool.lock(key, value, 10L), "lock 应成功");
        assertFalse(lockTool.unlock(key, "wrong-value"),
            "错误 value 解锁应被 Lua 脚本拒绝");
        assertTrue(lockTool.unlock(key, value), "正确 value 解锁应成功");
        log.info("✅ Redis Lua unlock 归属校验: wrong value 被拒绝");
    }
}
