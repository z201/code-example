package cn.z201.example.spring.redis.bloom;

import cn.hutool.core.util.RandomUtil;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootRedisBloomIntegrationTCase {

    // 门禁：在 Spring Context 启动前检测 Redis 可达性
    // 通过 = 继续跑测试；不通过 = Assumptions 优雅 SKIP（非 FAIL）
    // 测试进程在 compose 网络内时，host: redis 自动解析到内部 DNS
    @BeforeAll
    static void gate() {
        String host = System.getProperty("redis.host", "redis");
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
    BloomTool bloomTool;

    @Autowired
    RedisTemplate redisTemplate;

    @Test
    public void testBloom() {
        Set<String> keys = redisTemplate.keys("*");
        log.info("{}", keys);
        redisTemplate.delete(keys);
        String key = "u";
        log.info("init 异常或者错误都会报错 {}", bloomTool.init(key, "0.001", "10000000"));
        List<String> values = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Integer value = RandomUtil.randomInt(1000, 20000000);
            values.add(value.toString());
            Boolean result = bloomTool.add(key, value.toString());
            log.info("bf.add {} {} {} ", result, key, value);
        }
        Integer index = RandomUtil.randomInt(0, values.size());
        String value = values.get(index);
        Boolean result = bloomTool.exists(key, value);
        log.info("bf.exists {} {} {} ", result, key, value);
    }

}