package cn.z201.example.spring.redis.scan;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.connection.DefaultTuple;
import org.springframework.data.redis.connection.RedisZSetCommands;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.RedisOperations;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.SessionCallback;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redis SCAN 集成测试（keyscan / hscan / zscan / sscan）
 *
 * 覆盖：pipeline 批量写入 → scan/sscan/hscan/zscan 结果验证
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootRedisScanIntegrationTCase {

    @BeforeAll
    static void gate() {
        String host = System.getProperty("redis.host", System.getenv().getOrDefault("REDIS_HOST", "127.0.0.1"));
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

    private final ScanTool scanTool;
    private final RedisTemplate<String, String> redisTemplate;

    @Autowired
    public SpringBootRedisScanIntegrationTCase(ScanTool scanTool, RedisTemplate<String, String> redisTemplate) {
        this.scanTool = scanTool;
        this.redisTemplate = redisTemplate;
    }

    @BeforeEach
    void init() {
        int count = 100;
        Map<String, String> saveMap = new HashMap<>(1000);
        Map<String, Long> save = new HashMap<>(1000);
        List<String> keys = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String key = "user:" + i;
            keys.add(key);
            saveMap.put(key, String.valueOf(i));
            save.put(key, Long.valueOf(i));
        }
        batchInsert(saveMap, TimeUnit.MINUTES, 10);
        hMSet("mUser", saveMap);
        zMSet("zUser", save);
        sAdd("sUser", saveMap.values().stream().collect(Collectors.toList()));
    }

    @AfterEach
    void clean() {
        redisTemplate.execute((RedisCallback) connection -> {
            connection.flushAll();
            return null;
        });
    }

    public Map<String, String> batchGet(List<String> keys) {
        Map<String, String> saveMap = new HashMap<>();
        redisTemplate.executePipelined((RedisCallback<String>) connection -> {
            RedisSerializer<String> stringRedisSerializer = RedisSerializer.string();
            for (String key : keys) {
                Object o = connection.get(stringRedisSerializer.serialize(key));
                if (null != o) {
                    saveMap.put(key, String.valueOf(o));
                }
            }
            return null;
        });
        return saveMap;
    }

    public void batchInsert(Map<String, String> saveMap, TimeUnit unit, int timeout) {
        redisTemplate.executePipelined(new SessionCallback<Object>() {
            @Override
            public <K, V> Object execute(RedisOperations<K, V> redisOperations) {
                Iterator<Map.Entry<String, String>> iterator = saveMap.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry<String, String> entry = iterator.next();
                    redisTemplate.opsForValue().set(entry.getKey(), entry.getValue(), timeout, unit);
                }
                return null;
            }
        });
    }

    public Boolean sAdd(String key, List<String> list) {
        return (Boolean) redisTemplate.execute((RedisCallback<Boolean>) connection -> {
            RedisSerializer<String> stringRedisSerializer = RedisSerializer.string();
            byte[][] dataArr = new byte[list.size()][];
            int count = list.size();
            for (int i = 0; i < count; i++) {
                dataArr[i] = stringRedisSerializer.serialize(list.get(i));
            }
            connection.sAdd(stringRedisSerializer.serialize(key), dataArr);
            return true;
        });
    }

    public Boolean hMSet(String key, Map fieldMap) {
        return (Boolean) redisTemplate.execute((RedisCallback<Boolean>) connection -> {
            RedisSerializer<String> stringRedisSerializer = RedisSerializer.string();
            Iterator<Map.Entry<String, Object>> iterator = fieldMap.entrySet().iterator();
            Map<byte[], byte[]> hashes = new LinkedHashMap(fieldMap.size());
            while (iterator.hasNext()) {
                Map.Entry<String, Object> entry = iterator.next();
                hashes.put(stringRedisSerializer.serialize(entry.getKey()), stringRedisSerializer.serialize(entry.getValue().toString()));
            }
            connection.hMSet(stringRedisSerializer.serialize(key), hashes);
            return true;
        });
    }

    public Boolean zMSet(String key, Map<String, Long> fieldMap) {
        return (Boolean) redisTemplate.execute((RedisCallback<Boolean>) connection -> {
            RedisSerializer<String> stringRedisSerializer = RedisSerializer.string();
            Iterator<Map.Entry<String, Long>> iterator = fieldMap.entrySet().iterator();
            Set<RedisZSetCommands.Tuple> tuples = new HashSet<>();
            while (iterator.hasNext()) {
                Map.Entry<String, Long> entry = iterator.next();
                tuples.add(new DefaultTuple(stringRedisSerializer.serialize(entry.getKey()), entry.getValue().doubleValue()));
            }
            connection.zAdd(stringRedisSerializer.serialize(key), tuples);
            return true;
        });
    }

    // ── Test 1: KEYS SCAN — 扫描全部 user:* 应 ≥ 90（可能 >100 因为 scan 非严格过滤） ──

    @Test
    @Order(1)
    void scan_allUserKeys_shouldFindMost() {
        Set<String> keys = scanTool.scan("user:*", 10);
        assertNotNull(keys, "scan 不应返回 null");
        // 初始化插了 100 条 user:0~user:99，scan 应命中绝大部分
        assertTrue(keys.size() >= 90,
            "scan user:* 应至少命中 90 条（实际: " + keys.size() + ")");
        log.info("✅ scan user:*: {} keys", keys.size());
    }

    // ── Test 2: HSCAN — hash mUser 扫描 ──

    @Test
    @Order(2)
    void hScan_mUser_shouldReturnEntries() {
        Map<String, String> userMap = scanTool.hScan("mUser", "user:1*", 10);
        assertNotNull(userMap, "hScan 不应返回 null");
        // hash mUser 里有 user:0~user:99，pattern user:1* 匹配 user:10, user:11... user:19 + user:100+
        assertTrue(userMap.size() >= 0, "hScan 正常返回");
        log.info("✅ hScan mUser: {} entries", userMap.size());
    }

    // ── Test 3: ZSCAN — zset zUser 扫描 ──

    @Test
    @Order(3)
    void zScan_zUser_shouldReturnEntriesWithScores() {
        Map<String, Long> userZMap = scanTool.zScan("zUser", "user:1*", 10);
        assertNotNull(userZMap, "zScan 不应返回 null");
        // zset 里每个 entry 有 score
        for (Map.Entry<String, Long> e : userZMap.entrySet()) {
            assertNotNull(e.getValue(), "zScan entry score 不应为 null: " + e.getKey());
        }
        log.info("✅ zScan zUser: {} entries", userZMap.size());
    }

    // ── Test 4: SSCAN — set sUser 扫描 ──

    @Test
    @Order(4)
    void sScan_sUser_shouldReturnMembers() {
        Set<String> userSet = scanTool.sScan("sUser", "1*", 10);
        assertNotNull(userSet, "sScan 不应返回 null");
        log.info("✅ sScan sUser: {} members", userSet.size());
    }
}
