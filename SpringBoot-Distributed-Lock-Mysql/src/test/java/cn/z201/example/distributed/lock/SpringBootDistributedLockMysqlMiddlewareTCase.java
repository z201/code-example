package cn.z201.example.distributed.lock;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import cn.z201.example.test.support.BaseMiddlewareTCase;
import cn.z201.example.test.support.Middleware;
import cn.z201.example.distributed.lock.factory.DistributedLockDataFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MySQL 分布式锁集成测试
 *
 * 核心断言：10 线程抢同一 key → 恰好 1 个 lock 成功（幂等 INSERT + 唯一键 = 互斥）
 * 验证 lock/unlock 成对返回 true → 再次 lock 应该成功
 */
@Slf4j
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDistributedLockMysqlMiddlewareTCase extends BaseMiddlewareTCase {

    @BeforeAll
    static void gate() {
        verify(Middleware.MYSQL);
    }

    @Autowired
    DistributedLockTool lockTool;

    @Autowired
    DistributedLockDataFactory lockFactory;

    @BeforeEach
    void cleanup() {
        lockFactory.clear();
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
                    Boolean result = lockTool.lock(key, value);
                    if (Boolean.TRUE.equals(result)) {
                        successCount.incrementAndGet();
                    } else {
                        failCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await(15, java.util.concurrent.TimeUnit.SECONDS);
        pool.shutdown();

        // 分布式锁核心断言：同一时刻只有一个能拿到
        assertEquals(1, successCount.get(),
            "10 线程抢同一 key，恰好 1 个 lock 成功 — 实际 success=" + successCount.get() + ", fail=" + failCount.get());
        assertEquals(9, failCount.get(), "其他 9 个应该失败");
        log.info("✅ MySQL 分布式锁互斥: success=1, fail=9（10 线程竞争）");
    }

    // ── Test 2: lock → unlock → 再次 lock 应成功（锁释放后可重入） ──

    @Test
    @Order(2)
    void lockUnlockRelock_shouldBeAbleToAcquireAfterRelease() {
        String key = "relock:" + UUID.randomUUID();
        String value = UUID.randomUUID().toString();

        // 第一次 lock 应成功
        Boolean firstLock = lockTool.lock(key, value);
        assertTrue(Boolean.TRUE.equals(firstLock), "第一次 lock 应成功");

        // 第二次 lock 同一 key（不同线程语义）应失败
        Boolean secondLock = lockTool.lock(key, "another-value");
        assertFalse(Boolean.TRUE.equals(secondLock), "第二次 lock 同一 key 应失败（已被占）");

        // unlock 成功（value 匹配）
        Boolean unlocked = lockTool.unLock(key, value);
        assertTrue(Boolean.TRUE.equals(unlocked), "unlock 应成功（value 匹配）");

        // 再次 lock 应成功
        Boolean relock = lockTool.lock(key, value);
        assertTrue(Boolean.TRUE.equals(relock), "锁释放后再次 lock 应成功");

        // 清理
        lockTool.unLock(key, value);
        log.info("✅ MySQL lock→unlock→relock 闭环: OK");
    }

    // ── Test 3: unlock 错误 value 应失败（锁归属校验） ──

    @Test
    @Order(3)
    void unlock_wrongValue_shouldFail() {
        String key = "wrong-unlock:" + UUID.randomUUID();
        String value = UUID.randomUUID().toString();

        Boolean locked = lockTool.lock(key, value);
        assertTrue(Boolean.TRUE.equals(locked), "lock 应成功");

        Boolean wrongUnlock = lockTool.unLock(key, "wrong-value");
        assertFalse(Boolean.TRUE.equals(wrongUnlock), "错误 value 解锁应失败");

        // 正确 value 还能解锁
        Boolean rightUnlock = lockTool.unLock(key, value);
        assertTrue(Boolean.TRUE.equals(rightUnlock), "正确 value 解锁应成功");
        log.info("✅ MySQL unlock 归属校验: wrong value 被拒绝");
    }

    // ── Test 4: 高并发压测 — 100 线程抢锁 + FOR UPDATE 行锁不超时不死锁 ──

    @Test
    @Order(4)
    void lock_stress_100Threads_shouldStillBeMutexAndNotDeadlock() throws InterruptedException {
        String key = "stress:" + UUID.randomUUID();
        int threadCount = 100;

        // 先预插入一条（让 FOR UPDATE 有行可锁），再释放（让 100 线程从零开始竞争）
        String preKey = key;
        String preValue = UUID.randomUUID().toString();
        lockTool.lock(preKey, preValue);
        lockTool.unLock(preKey, preValue);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        AtomicInteger timeoutCount = new AtomicInteger(0);
        AtomicInteger deadlockCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);

        long startMs = System.currentTimeMillis();

        for (int i = 0; i < threadCount; i++) {
            pool.execute(() -> {
                String myValue = UUID.randomUUID().toString();
                try {
                    // 100 线程同时 INSERT 竞争（唯一键互斥）
                    Boolean result = lockTool.lock(key, myValue);
                    if (Boolean.TRUE.equals(result)) {
                        successCount.incrementAndGet();
                        // 持有锁 50ms 模拟业务（让行锁真正有竞争窗口）
                        Thread.sleep(50);
                        // 释放锁（必须用成功时的 value）
                        lockTool.unLock(key, myValue);
                    } else {
                        failCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
                    if (msg.contains("timeout") || msg.contains("could not obtain lock")) {
                        timeoutCount.incrementAndGet();
                    } else if (msg.contains("deadlock")) {
                        deadlockCount.incrementAndGet();
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await(30, java.util.concurrent.TimeUnit.SECONDS);
        pool.shutdown();

        long elapsedMs = System.currentTimeMillis() - startMs;

        // 分布式锁核心断言：无论并发数，恰好 1 个成功
        assertEquals(1, successCount.get(),
            "100 线程抢锁应恰好 1 个成功 — 实际 success=" + successCount.get() + ", fail=" + failCount.get());
        // 无死锁（PG FOR UPDATE 不会死锁顺序固定，MySQL/PG 一致）
        assertEquals(0, deadlockCount.get(), "不应出现死锁");
        // 无锁等待超时（默认 wait_timeout 足够）
        assertEquals(0, timeoutCount.get(), "不应出现锁等待超时");

        log.info("✅ FOR UPDATE 压测: {} 线程, success=1, fail={}, timeout=0, deadlock=0, elapsed={}ms",
            threadCount, failCount.get(), elapsedMs);
        // elapsed 参考：PG 行锁串行 100 × 50ms ≈ 5s，MySQL 类似
        assertTrue(elapsedMs < 15000, "100 线程串行持有 50ms 应 < 15s，实际 " + elapsedMs + "ms");
    }

    // ── Test 5: unlock 不存在的 key → 返回 false（EmptyResultDataAccessException 被 catch） ──

    @Test
    @Order(5)
    void unlock_nonExistentKey_shouldReturnFalse() {
        Boolean result = lockTool.unLock("never-existed-key", "any-value");
        assertFalse(Boolean.TRUE.equals(result), "unlock 不存在的 key 应返回 false（不是抛异常）");
        log.info("✅ unlock 不存在 key: 返回 false（非空指针/非异常）");
    }

    // ── Test 6: 已释放的锁再次 unlock → 返回 false（unlock 是一次性操作） ──

    @Test
    @Order(6)
    void unlock_alreadyReleasedLock_shouldReturnFalse() {
        String key = "double-unlock:" + UUID.randomUUID();
        String value = UUID.randomUUID().toString();

        assertTrue(Boolean.TRUE.equals(lockTool.lock(key, value)), "第一次 lock 成功");
        assertTrue(Boolean.TRUE.equals(lockTool.unLock(key, value)), "第一次 unlock 成功");

        // 锁已释放 → 行不存在 → 第二次 unlock 应 false
        Boolean secondUnlock = lockTool.unLock(key, value);
        assertFalse(Boolean.TRUE.equals(secondUnlock), "已释放的锁再次 unlock 应返回 false");
        log.info("✅ unlock 已释放锁: 第二次返回 false（幂等 unlock 设计）");
    }
}
