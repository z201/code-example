package cn.z201.example.distributed.zookeeper;

import lombok.extern.slf4j.Slf4j;
import org.apache.zookeeper.KeeperException;
import org.apache.zookeeper.ZooKeeper;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import javax.annotation.Resource;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureMockMvc
// 指定单元测试方法顺序

    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDistributedLockZookeeperIntegrationTCase {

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

    @Resource
    private ZooKeeper zkClient;

    @Test
    public void testLock() throws InterruptedException, KeeperException {
        int count = 10;
        CountDownLatch countDownLatch = new CountDownLatch(count);
        ExecutorService executorService = Executors.newFixedThreadPool(count);
        try {
            for (int i = 0; i < count; i++) {
                executorService.execute(() -> {
                    try {
                        DistributedLockZookeeperTool distributedLockZookeeperTool = new DistributedLockZookeeperTool(
                                zkClient);
                        Thread.sleep(1000);
                        log.info(" lock {} ", distributedLockZookeeperTool.tryLock());
                        distributedLockZookeeperTool.close();
                    }
                    catch (Exception e) {
                        e.printStackTrace();
                    }
                    countDownLatch.countDown();
                });
            }
            countDownLatch.await();
        }
        catch (InterruptedException e) {
            e.printStackTrace();
        }
        executorService.shutdown();
        DistributedLockZookeeperTool distributedLockZookeeperTool = new DistributedLockZookeeperTool(zkClient);
        log.info("{}", distributedLockZookeeperTool.list());
    }

}