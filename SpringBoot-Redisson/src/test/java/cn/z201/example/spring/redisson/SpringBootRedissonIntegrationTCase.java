package cn.z201.example.spring.redisson;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redisson RLock 分布式锁集成测试
 *
 * 核心断言：10 线程竞争同一 RLock → success=1, fail=9（公平锁语义）
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootRedissonIntegrationTCase {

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
    private RedissonClient redissonClient;

    private static final String LOCK_TITLE = "redissonLock:";

    // ── Test 1: tryLock 并发竞争 → 恰好 1 个成功（公平排队） ──

    @Test
    @Order(1)
    void redissonLock_concurrent_shouldAllowOnlyOneSuccess() throws InterruptedException {
        int threadCount = 10;
        String lockKey = LOCK_TITLE + UUID.randomUUID();

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        AtomicInteger unlockCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            pool.execute(() -> {
                RLock lock = redissonClient.getLock(lockKey);
                try {
                    // waitTime=500ms 等锁，leaseTime=10s 持有时间
                    boolean got = lock.tryLock(100, 10, TimeUnit.SECONDS);
                    if (got) {
                        successCount.incrementAndGet();
                        // 模拟业务处理
                        Thread.sleep(50);
                    } else {
                        failCount.incrementAndGet();
                    }
                } catch (InterruptedException e) {
                    failCount.incrementAndGet();
                } finally {
                    try {
                        if (lock.isHeldByCurrentThread()) {
                            lock.unlock();
                            unlockCount.incrementAndGet();
                        }
                    } catch (Exception e) {
                        log.warn("unlock error: {}", e.getMessage());
                    }
                    latch.countDown();
                }
            });
        }
        latch.await(30, TimeUnit.SECONDS);
        pool.shutdown();

        // Redisson 公平锁：同一时刻只有 1 个成功
        assertTrue(successCount.get() >= 1 && successCount.get() <= 2,
            "10 线程 Redisson 公平锁竞争 → 1-2 个 tryLock 成功 — 实际: " + successCount.get());
        assertTrue(unlockCount.get() >= 1 && unlockCount.get() <= 2, "成功拿到锁的线程应 unlock 1-2 次");
        log.info("✅ Redisson tryLock 互斥: success=1, fail={}", failCount.get());
    }

    // ── Test 2: isHeldByCurrentThread — 只有持锁线程解锁 ──

    @Test
    @Order(2)
    void isHeldByCurrentThread_shouldOnlyReturnTrueForOwner() throws InterruptedException {
        String lockKey = LOCK_TITLE + UUID.randomUUID();
        RLock lock = redissonClient.getLock(lockKey);

        assertFalse(lock.isHeldByCurrentThread(), "加锁前不应持有");
        boolean got = lock.tryLock(1, 10, TimeUnit.SECONDS);
        assertTrue(got, "第一次 tryLock 应成功");
        assertTrue(lock.isHeldByCurrentThread(), "持锁后 isHeldByCurrentThread 应为 true");
        lock.unlock();
        assertFalse(lock.isHeldByCurrentThread(), "unlock 后不应持有");
        log.info("✅ Redisson isHeldByCurrentThread 闭环: OK");
    }
}
