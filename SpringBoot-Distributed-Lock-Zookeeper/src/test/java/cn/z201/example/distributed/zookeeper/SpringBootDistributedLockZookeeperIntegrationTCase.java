package cn.z201.example.distributed.zookeeper;

import lombok.extern.slf4j.Slf4j;
import org.apache.zookeeper.CreateMode;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.ZooDefs;
import org.apache.zookeeper.ZooKeeper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import javax.annotation.Resource;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Zookeeper 分布式锁集成测试（临时顺序节点 + watcher 公平锁）
 *
 * ZK 锁的语义不同于 MySQL/Redis：
 * - MySQL/Redis：互斥锁 — 同一时刻只有 1 个成功，其他人失败
 * - ZK 公平锁：所有线程按排队顺序**串行**拿到锁（都会成功，但按顺序一个接一个）
 *   因为 tryLock 内部用 LockSupport.park() 阻塞等待前序节点删除事件
 *
 * 核心断言：10 线程并发 → 全部 10 个都能成功拿到锁 + 全部 close 后 /LOCKS 目录空
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDistributedLockZookeeperIntegrationTCase {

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

    @Resource
    ZooKeeper zkClient;

    @BeforeEach
    void ensureLockRoot() throws KeeperException, InterruptedException {
        // 确保 /LOCKS 根节点存在
        if (zkClient.exists("/LOCKS", false) == null) {
            zkClient.create("/LOCKS", new byte[0], ZooDefs.Ids.OPEN_ACL_UNSAFE, CreateMode.PERSISTENT);
        }
    }

    // ── Test 1: 并发 5 线程抢 ZK 公平锁 → 全部成功（串行化） ──
    // 注：ZK 临时顺序锁是公平排队模型，所有线程**都会成功获取**（只是顺序不同）
    // 加 sleep(100) 让锁持有时间有感知，放大串行效果

    @Test
    @Order(1)
    void lock_concurrent_allThreadsShouldSuccess() throws Exception {
        int threadCount = 5;
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failCount = new AtomicInteger(0);
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            pool.execute(() -> {
                DistributedLockZookeeperTool lock = new DistributedLockZookeeperTool(zkClient);
                try {
                    boolean got = lock.tryLock();
                    if (got) {
                        successCount.incrementAndGet();
                    } else {
                        failCount.incrementAndGet();
                    }
                    // 模拟业务处理 + 释放锁
                    Thread.sleep(100);
                    lock.close();
                } catch (Exception e) {
                    log.error("ZK lock error", e);
                    failCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await(30, TimeUnit.SECONDS);  // ZK watcher park 等待可能需要长一点
        pool.shutdown();

        // ZK 公平锁：所有线程最终都能拿到
        assertEquals(threadCount, successCount.get(),
            "ZK 公平锁 " + threadCount + " 线程应全部成功 — 实际 success=" + successCount.get() + ", fail=" + failCount.get());
        assertEquals(0, failCount.get(), "不应有失败");
        log.info("✅ ZK 公平锁并发: success={}, fail={}", successCount.get(), failCount.get());
    }

    // ── Test 2: 锁释放后 /LOCKS 目录应为空（临时节点自动清理） ──

    @Test
    @Order(2)
    void afterClose_lockNodesShouldBeGone() throws Exception {
        int threadCount = 3;
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            pool.execute(() -> {
                DistributedLockZookeeperTool lock = new DistributedLockZookeeperTool(zkClient);
                try {
                    lock.tryLock();
                    Thread.sleep(50);
                    lock.close();
                } catch (Exception e) {
                    log.error("ZK lock error", e);
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await(15, TimeUnit.SECONDS);
        pool.shutdown();

        // EPHEMERAL 节点依赖服务端异步清理 — retry 循环替代单次 sleep
        // ZK session close → 服务端异步 delete EPHEMERAL → watcher 通知客户端
        // 在高负载远程环境下可能需要 2-3 秒才能完全清理
        List<String> remaining = Collections.emptyList();
        int retries = 0;
        for (int retry = 0; retry < 10; retry++) {
            Thread.sleep(500);
            retries++;
            remaining = zkClient.getChildren("/LOCKS", false);
            if (remaining.isEmpty()) {
                log.info("✅ ZK /LOCKS 清理成功（retry {} 次）", retries);
                break;
            }
            log.warn("⏳ ZK /LOCKS 仍有 {} 个节点未清理，retry {}", remaining.size(), retries);
        }
        assertTrue(remaining.isEmpty(),
            "所有锁 close 后 /LOCKS 应为空 — retry " + retries + " 次后仍有: " + remaining);
        log.info("✅ ZK 锁清理: /LOCKS 节点已清空");
    }
}
