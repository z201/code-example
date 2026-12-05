package cn.z201.example.spring.mybatis.audit;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@AutoConfigureMockMvc
// 指定单元测试方法顺序

    @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootMybatisAuditIntegrationTCase {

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

    @Test
    public void initData() {
        int count = 10;
        CountDownLatch countDownLatch = new CountDownLatch(count);
        ExecutorService executorService = Executors.newFixedThreadPool(count);
        for (int i = 0; i < count; i++) {
            executorService.execute(() -> {
                // accountDao.insert(accountToolService.create());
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
    }

}