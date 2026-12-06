package cn.z201.example.spring.redis.cache.breakdown;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redis 缓存击穿（Cache Breakdown）示例集成测试
 *
 * 注：本模块是**纯 Redis** 缓存击穿场景模拟，不依赖 MySQL
 * （AppApplicationServiceImpl.findById 的数据源是内存 mock，不是 JdbcTemplate）
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootRedisCacheBreakdownIntegrationTCase {

    /** 门禁：Redis 可达（只检查 Redis，MySQL 不需要） */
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
    private RedisTemplate<String, String> redisTemplate;

    @Autowired
    AppApplicationServiceImpl service;

    @BeforeEach
    void cleanup() {
        Set<String> keys = redisTemplate.keys("*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    }

    // ── Test 1: all() 返回列表非空 ──

    @Test
    @Order(1)
    void dataView_all_shouldReturnPersonList() {
        List<Map<String, Object>> personList = service.all();
        assertNotNull(personList, "all() 不应返回 null");
        assertFalse(personList.isEmpty(), "all() 应返回至少一条 person");
        assertNotNull(personList.get(0).get("id"), "person.id 不应为空");
        log.info("✅ all() 返回 {} 条", personList.size());
    }

    // ── Test 2: findById 命中缓存击穿保护 ──

    @Test
    @Order(2)
    void findCacheById_shouldReturnResult() {
        // 第一次调用 — 模拟缓存击穿保护逻辑（不存在的 id）
        Map<String, Object> result = service.findCacheById("9999", 1000L, 10000L);
        assertNotNull(result, "findCacheById 应返回非 null");
        log.info("✅ findCacheById 缓存击穿保护: OK");
    }

    // ── Test 3: Redis keys 操作正常（基础连通性） ──

    @Test
    @Order(3)
    void redis_shouldBeWritableAndReadable() {
        redisTemplate.opsForValue().set("test:breakdown:hello", "world");
        String val = redisTemplate.opsForValue().get("test:breakdown:hello");
        assertEquals("world", val, "Redis set/get 应能往返");
        redisTemplate.delete("test:breakdown:hello");
        log.info("✅ Redis set/get 基础连通: OK");
    }
}
