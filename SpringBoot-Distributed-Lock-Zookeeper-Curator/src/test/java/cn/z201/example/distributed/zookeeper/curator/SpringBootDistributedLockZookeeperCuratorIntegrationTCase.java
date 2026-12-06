package cn.z201.example.distributed.zookeeper.curator;

import lombok.extern.slf4j.Slf4j;
import org.apache.curator.framework.CuratorFramework;
import org.apache.curator.framework.recipes.locks.InterProcessMutex;
import org.apache.curator.framework.recipes.locks.InterProcessSemaphoreMutex;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import javax.annotation.Resource;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Curator 分布式锁集成测试（基于 Curator Framework 集群连接）
 *
 * 与单实例 Lock-ZK 的差异：
 * - 单实例 Lock-ZK：原生 ZooKeeper API 手写临时顺序节点 + watcher（公平锁 + park 阻塞）
 * - Curator 锁：InterProcessMutex/InterProcessSemaphoreMutex（Curator 框架封装）
 *   · InterProcessMutex：可重入 + 公平排队（标准分布式锁）
 *   · InterProcessSemaphoreMutex：不可重入 + 公平排队
 *
 * run-integration.sh 会自动起 ZK 3 节点集群（zk-cluster override），
 * Curator 连接串通过 Maven -D zookeeper.curator.connectString 覆盖 application-test.yml
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDistributedLockZookeeperCuratorIntegrationTCase {

    /** 锁竞争线程数（Curator 公平排队，10 线程最终都能拿到锁） */
    private static final int THREAD_COUNT = 10;
    /** 每个线程锁持有时间（ms） */
    private static final int HOLD_MS = 100;
    /** tryAcquire 超时（Curator 公平排队，给够时间让所有线程都能轮到） */
    private static final int ACQUIRE_TIMEOUT_SEC = 30;

    /** Curator 锁的根路径（和 DistributedLockZookeeperCuratorTool.ROOT_PATH_LOCK 保持一致） */
    private static final String LOCK_ROOT_PATH = "/lock";

    @BeforeAll
    static void gate() {
        String host = System.getProperty("zookeeper.host", System.getenv().getOrDefault("ZK_HOST", "127.0.0.1"));
        int port = Integer.parseInt(System.getProperty("zookeeper.port", "2181"));
        log.info("🔒 门禁检测 Zookeeper 可达性: {}:{}", host, port);
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 3000);
            log.info("✅ Zookeeper 可达，门禁通过");
        } catch (Exception e) {
            log.warn("⚠️  门禁跳过: Zookeeper 不可达 - {}", e.getMessage());
            Assumptions.assumeFalse(true, "门禁跳过: Zookeeper 不可达 - " + e.getMessage());
        }
    }

    @Resource(name = "curatorFramework")
    private CuratorFramework curator;

    // ── Test 1: InterProcessMutex 可重入锁 — 公平排队全部成功 ──
    // Curator 的 InterProcessMutex 底层是临时顺序节点 + watcher，公平排队：
    // 所有 10 个线程最终都能拿到锁（不会有失败者），只是排队等待
    // 用 tryAcquire 带超时避免永久阻塞（Curator acquire() 无超时版本会死等）

    @Test
    @Order(1)
    void interProcessMutex_10Threads_allShouldAcquire() throws Exception {
        String path = "/curator-test-mutex-" + UUID.randomUUID().toString().substring(0, 8);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(THREAD_COUNT);
        ExecutorService pool = Executors.newFixedThreadPool(THREAD_COUNT);

        List<Long> acquireTimes = Collections.synchronizedList(new ArrayList<>());
        List<Long> releaseTimes = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < THREAD_COUNT; i++) {
            pool.execute(() -> {
                InterProcessMutex lock = new InterProcessMutex(curator, path);
                boolean acquired = false;
                try {
                    acquired = lock.acquire(ACQUIRE_TIMEOUT_SEC, TimeUnit.SECONDS);
                    if (acquired) {
                        acquireTimes.add(System.currentTimeMillis());
                        successCount.incrementAndGet();
                        Thread.sleep(HOLD_MS);
                    } else {
                        log.warn("⏳ acquire 超时（{}s），线程放弃", ACQUIRE_TIMEOUT_SEC);
                        failCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    log.error("❌ Mutex lock 异常", e);
                    failCount.incrementAndGet();
                } finally {
                    try {
                        if (acquired) {
                            releaseTimes.add(System.currentTimeMillis());
                            lock.release();
                        }
                    } catch (Exception e) {
                        log.warn("release 异常（可能已被 session 清理）", e);
                    }
                    latch.countDown();
                }
            });
        }
        latch.await(THREAD_COUNT * ACQUIRE_TIMEOUT_SEC + 5, TimeUnit.SECONDS);
        pool.shutdown();

        // 核心断言：Curator 公平锁——所有线程最终都能成功拿到
        assertEquals(THREAD_COUNT, successCount.get(),
            "InterProcessMutex " + THREAD_COUNT + " 线程应全部成功 — 实际 success=" + successCount.get() + ", fail=" + failCount.get());
        assertEquals(0, failCount.get(), "不应有失败");
        log.info("✅ Mutex 并发: success={}, fail={}, acquireTimes={}, releaseTimes={}",
            successCount.get(), failCount.get(), acquireTimes.size(), releaseTimes.size());
    }

    // ── Test 2: InterProcessMutex 串行化验证 — 锁持有期不重叠 ──
    // 额外断言：验证 Curator 锁确实是互斥的
    // 方法：记录每个线程持锁期间的"进入时刻"和"退出时刻"
    // 断言：任意两个线程的时间段不重叠（前一个 release ≤ 后一个 acquire）

    @Test
    @Order(2)
    void interProcessMutex_lockShouldBeExclusive() throws Exception {
        String path = "/curator-test-mutex-excl-" + UUID.randomUUID().toString().substring(0, 8);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(THREAD_COUNT);
        ExecutorService pool = Executors.newFixedThreadPool(THREAD_COUNT);

        // 记录每个线程 [acquireTime, releaseTime]，用于后续判断时间重叠
        List<long[]> intervals = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < THREAD_COUNT; i++) {
            pool.execute(() -> {
                InterProcessMutex lock = new InterProcessMutex(curator, path);
                boolean acquired = false;
                long acquireTime = 0;
                long releaseTime = 0;
                try {
                    acquired = lock.acquire(ACQUIRE_TIMEOUT_SEC, TimeUnit.SECONDS);
                    if (acquired) {
                        acquireTime = System.currentTimeMillis();
                        Thread.sleep(HOLD_MS);
                        releaseTime = System.currentTimeMillis();
                        intervals.add(new long[]{acquireTime, releaseTime});
                        successCount.incrementAndGet();
                    } else {
                        failCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    log.error("Mutex lock 异常", e);
                    failCount.incrementAndGet();
                } finally {
                    try {
                        if (acquired) lock.release();
                    } catch (Exception ignored) {}
                    latch.countDown();
                }
            });
        }
        latch.await(THREAD_COUNT * ACQUIRE_TIMEOUT_SEC + 5, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(THREAD_COUNT, successCount.get(), "全部线程应成功获取锁");

        // 验证时间不重叠：按 acquireTime 排序后，interval[i].release ≤ interval[i+1].acquire
        intervals.sort((a, b) -> Long.compare(a[0], b[0]));
        for (int i = 0; i < intervals.size() - 1; i++) {
            long prevRelease = intervals.get(i)[1];
            long nextAcquire = intervals.get(i + 1)[0];
            assertTrue(prevRelease <= nextAcquire,
                "Curator 锁未互斥：线程" + i + "释放(" + prevRelease + ") > 下一线程acquire(" + nextAcquire + ")");
        }
        log.info("✅ Mutex 串行化验证通过 — {} 个线程时间段全部不重叠", intervals.size());
    }

    // ── Test 3: InterProcessSemaphoreMutex 不可重入锁 — 同样公平排队 ──
    // SemaphoreMutex 和 Mutex 几乎一样，唯一差异是不可重入（同一线程二次 acquire 会死锁）
    // 所以这里只验证：多线程公平排队全部成功
    // 不复用 path（UUID 保证每次独立）

    @Test
    @Order(3)
    void semaphoreMutex_10Threads_allShouldAcquire() throws Exception {
        String path = "/curator-test-semaphore-" + UUID.randomUUID().toString().substring(0, 8);

        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(THREAD_COUNT);
        ExecutorService pool = Executors.newFixedThreadPool(THREAD_COUNT);

        for (int i = 0; i < THREAD_COUNT; i++) {
            pool.execute(() -> {
                InterProcessSemaphoreMutex lock = new InterProcessSemaphoreMutex(curator, path);
                boolean acquired = false;
                try {
                    acquired = lock.acquire(ACQUIRE_TIMEOUT_SEC, TimeUnit.SECONDS);
                    if (acquired) {
                        Thread.sleep(HOLD_MS);
                        successCount.incrementAndGet();
                    } else {
                        failCount.incrementAndGet();
                    }
                } catch (Exception e) {
                    log.error("❌ SemaphoreMutex lock 异常", e);
                    failCount.incrementAndGet();
                } finally {
                    try {
                        if (acquired) lock.release();
                    } catch (Exception ignored) {}
                    latch.countDown();
                }
            });
        }
        latch.await(THREAD_COUNT * ACQUIRE_TIMEOUT_SEC + 5, TimeUnit.SECONDS);
        pool.shutdown();

        assertEquals(THREAD_COUNT, successCount.get(),
            "InterProcessSemaphoreMutex " + THREAD_COUNT + " 线程应全部成功 — 实际 success=" + successCount.get() + ", fail=" + failCount.get());
        assertEquals(0, failCount.get(), "不应有失败");
        log.info("✅ SemaphoreMutex 并发: success={}, fail={}", successCount.get(), failCount.get());
    }

    // ── Test 4: 锁节点清理 — 所有线程结束后 namespace/lock 下不应残留子节点 ──
    // Curator 锁释放后会自动删除自己的临时顺序节点，验证这一点

    @Test
    @Order(4)
    void afterClose_lockNodesShouldBeGone() throws Exception {
        String path = "/curator-test-cleanup-" + UUID.randomUUID().toString().substring(0, 8);

        CountDownLatch latch = new CountDownLatch(THREAD_COUNT);
        ExecutorService pool = Executors.newFixedThreadPool(THREAD_COUNT);

        for (int i = 0; i < THREAD_COUNT; i++) {
            pool.execute(() -> {
                InterProcessMutex lock = new InterProcessMutex(curator, path);
                boolean acquired = false;
                try {
                    acquired = lock.acquire(ACQUIRE_TIMEOUT_SEC, TimeUnit.SECONDS);
                    if (acquired) Thread.sleep(50);
                } catch (Exception ignored) {}
                finally {
                    try {
                        if (acquired) lock.release();
                    } catch (Exception ignored) {}
                    latch.countDown();
                }
            });
        }
        latch.await(THREAD_COUNT * ACQUIRE_TIMEOUT_SEC + 5, TimeUnit.SECONDS);
        pool.shutdown();

        // 等 Curator session 删除所有临时节点（close 后应立即清理）
        Thread.sleep(300);

        // 用 Curator 读回该路径下的子节点
        List<String> remaining = curator.getChildren().forPath(path);
        assertTrue(remaining.isEmpty(),
            "所有锁 release 后 Curator 锁路径下不应有残留 — 剩余: " + remaining);
        log.info("✅ Curator 锁清理: {} 节点已清空（或路径已删除）", remaining.size());
    }
}
