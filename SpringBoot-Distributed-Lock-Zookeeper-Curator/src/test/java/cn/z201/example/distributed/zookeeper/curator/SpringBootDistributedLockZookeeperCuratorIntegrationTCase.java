package cn.z201.example.distributed.zookeeper.curator;

import cn.z201.example.distributed.zookeeper.curator.AppApplication;
import cn.z201.example.distributed.zookeeper.curator.DistributedLockZookeeperCuratorTool;
import lombok.extern.slf4j.Slf4j;
import org.apache.curator.framework.CuratorFramework;
import org.apache.curator.framework.recipes.locks.InterProcessMutex;
import org.apache.curator.framework.recipes.locks.InterProcessSemaphoreMutex;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import javax.annotation.Resource;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.UUID;
import java.util.concurrent.*;

@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureMockMvc
// 指定单元测试方法顺序

    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDistributedLockZookeeperCuratorIntegrationTCase {

    @BeforeAll
    static void gate() {
        String host = System.getProperty("zookeeper.host", "127.0.0.1");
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

    @Autowired
    DistributedLockZookeeperCuratorTool distributedLockZookeeperCuratorTool;

    @Resource(name = "curatorFramework")
    private CuratorFramework curatorFramework;

    @Test
    public void testInterProcessMutexLock() {
        int count = 10;
        String key = UUID.randomUUID().toString();
        CountDownLatch countDownLatch = new CountDownLatch(count);
        ExecutorService executorService = Executors.newFixedThreadPool(count);
        try {
            for (int i = 0; i < count; i++) {
                executorService.execute(() -> {
                    String path = distributedLockZookeeperCuratorTool.createPathKey(key);
                    InterProcessMutex lock = new InterProcessMutex(curatorFramework, path);
                    try {
                        lock.acquire();
                        log.info("{} 获取的到锁", Thread.currentThread().getName());
                        Thread.sleep(2000);
                        lock.release();
                        log.info("{} 释放锁", Thread.currentThread().getName());
                        countDownLatch.countDown();
                    }
                    catch (Exception e) {

                    }
                    finally {
                        try {
                            lock.release();
                        }
                        catch (Exception e) {
                            // log.error("release error {}",e.getMessage());
                        }
                    }
                });
            }
            countDownLatch.await();
        }
        catch (Exception e) {
            e.printStackTrace();
        }
        executorService.shutdown();
        try {
            Thread.sleep(10000);
        }
        catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

    @Test
    public void testInterProcessSemaphoreMutexLock() {
        int count = 10;
        String key = UUID.randomUUID().toString();
        CountDownLatch countDownLatch = new CountDownLatch(count);
        ExecutorService executorService = Executors.newFixedThreadPool(count);
        try {
            for (int i = 0; i < count; i++) {
                executorService.execute(() -> {
                    String path = distributedLockZookeeperCuratorTool.createPathKey(key);
                    InterProcessSemaphoreMutex lock = new InterProcessSemaphoreMutex(curatorFramework, path);
                    try {
                        lock.acquire();
                        log.info("{} 获取的到锁", Thread.currentThread().getName());
                        Thread.sleep(2000);
                        lock.release();
                        log.info("{} 释放锁", Thread.currentThread().getName());
                        countDownLatch.countDown();
                    }
                    catch (Exception e) {

                    }
                    finally {
                        try {
                            lock.release();
                        }
                        catch (Exception e) {
                            // log.error("release error {}",e.getMessage());
                        }
                    }
                });
            }
            countDownLatch.await();
        }
        catch (Exception e) {
            e.printStackTrace();
        }
        executorService.shutdown();
        try {
            Thread.sleep(10000);
        }
        catch (InterruptedException e) {
            e.printStackTrace();
        }
    }

}