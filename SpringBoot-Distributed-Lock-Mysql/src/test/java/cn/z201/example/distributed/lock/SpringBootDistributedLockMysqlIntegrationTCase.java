package cn.z201.example.distributed.lock;

import lombok.extern.slf4j.Slf4j;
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

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureMockMvc
// 指定单元测试方法顺序

    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDistributedLockMysqlIntegrationTCase {

    @BeforeAll
    static void gate() {
        String host = System.getProperty("mysql.host", "127.0.0.1");
        int port = Integer.parseInt(System.getProperty("mysql.port", "3306"));
        log.info("🔒 门禁检测 MySQL 可达性: {}:{}", host, port);
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 3000);
            log.info("✅ MySQL 可达，门禁通过");
        } catch (Exception e) {
            log.warn("⚠️  门禁跳过: MySQL 不可达 - {}", e.getMessage());
            Assumptions.assumeFalse(true, "门禁跳过: MySQL 不可达 - " + e.getMessage());
        }
    }

    @Autowired
    DistributedLockTool distributedLockTool;

    @Test
    public void lock() {
        int count = 10;
        String key = UUID.randomUUID().toString();
        String value = UUID.randomUUID().toString();
        CountDownLatch countDownLatch = new CountDownLatch(count);
        ExecutorService executorService = Executors.newFixedThreadPool(count);
        for (int i = 0; i < count; i++) {
            executorService.execute(() -> {
                Boolean result = distributedLockTool.lock(key, value);
                log.info("lock result {} {} {} ", result, key, value);
                countDownLatch.countDown();
            });
        }
        try {
            countDownLatch.await();
        }
        catch (InterruptedException e) {
            e.printStackTrace();
        }
        executorService.shutdown();
        unLock(key, value);
    }

    public void unLock(String key, String value) {
        Boolean result = distributedLockTool.unLock(key, value);
        log.info("unLock result {} {}  ", result, key);
    }

}