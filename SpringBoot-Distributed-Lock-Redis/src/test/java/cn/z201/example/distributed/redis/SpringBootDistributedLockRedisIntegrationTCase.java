package cn.z201.example.distributed.redis;

import cn.z201.example.distributed.redis.AppApplication;
import cn.z201.example.distributed.redis.DistributedLockRedisTool;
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
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Set;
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
public class SpringBootDistributedLockRedisIntegrationTCase {

    @BeforeAll
    static void gate() {
        String host = System.getProperty("redis.host", "127.0.0.1");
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
    DistributedLockRedisTool distributedLockRedisTool;

    @Autowired
    RedisTemplate redisTemplate;

    @Test
    public void testLock() {
        int count = 10;
        CountDownLatch countDownLatch = new CountDownLatch(count);
        String key = UUID.randomUUID().toString();
        ExecutorService executorService = Executors.newFixedThreadPool(count);
        try {
            for (int i = 0; i < count; i++) {
                executorService.execute(() -> {
                    log.info(" lock {} key  {} ", distributedLockRedisTool.lock(key, key, 10L), key);
                    countDownLatch.countDown();
                });
            }
            countDownLatch.await();
        }
        catch (InterruptedException e) {
            e.printStackTrace();
        }
        Set<String> keys = redisTemplate.keys("*");
        log.info("keys {}", keys.toString());
        for (String item : keys) {
            item = item.replace("lock:", "");
            log.info("unlock {} {}", distributedLockRedisTool.unlock(item, item), item);
        }
        executorService.shutdown();
    }

    @Test
    public void delKeys() {
        Set<String> keys = redisTemplate.keys("*");
        log.info("keys {}", keys.toString());
        redisTemplate.delete(keys);
    }

}