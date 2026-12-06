package cn.z201.redis;

import cn.z201.example.spring.redis.geo.AppApplication;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.geo.Circle;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Point;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redis GEO 地理位置集成测试（StringRedisTemplate）
 *
 * 覆盖：GEOADD → GEOPOS → GEODIST → GEORADIUS 完整链路 + 距离单位换算 + zCard 验证
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootRedisGeoIntegrationTCase {

    private static final String GEO_KEY = "geo:tc:hangzhou";

    /** 门禁：Redis 可达 */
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

    @Autowired
    StringRedisTemplate redisTemplate;

    @BeforeEach
    void setupGeoData() {
        redisTemplate.delete(GEO_KEY);

        // 5 个杭州地标（真实经纬度）
        Map<String, Point> points = new LinkedHashMap<>();
        points.put("jichun", new Point(120.075338, 30.294845));
        points.put("xishou", new Point(120.081806, 30.294907));
        points.put("dieyuan", new Point(120.070452, 30.294221));
        points.put("caifu", new Point(120.077854, 30.296342));
        points.put("jiucheng", new Point(120.055468, 30.284523));

        Long added = redisTemplate.opsForGeo().add(GEO_KEY, points);
        assertEquals(5L, added, "GEOADD 应返回 5");
        log.info("✅ GEOADD 5 个点");
    }

    @AfterEach
    void cleanup() {
        redisTemplate.delete(GEO_KEY);
    }

    // ── Test 1: GEOPOS 应返回精确经纬度（带容差） ──

    @Test
    @Order(1)
    void geoPosition_shouldReturnAccurateCoordinates() {
        List<Point> positions = redisTemplate.opsForGeo().position(GEO_KEY, "jichun", "xishou");
        assertNotNull(positions);
        assertEquals(2, positions.size());

        Point p1 = positions.get(0);
        assertTrue(Math.abs(p1.getX() - 120.075338) < 0.001,
            "jichun 经度应 ≈ 120.075 — 实际: " + p1.getX());
        assertTrue(Math.abs(p1.getY() - 30.294845) < 0.001,
            "jichun 纬度应 ≈ 30.295 — 实际: " + p1.getY());
        log.info("✅ GEOPOS: jichun=({},{})", p1.getX(), p1.getY());
    }

    // ── Test 2: GEODIST 返回合理距离（km 单位） ──

    @Test
    @Order(2)
    void geoDistance_shouldReturnReasonableKm() {
        Distance dist = redisTemplate.opsForGeo().distance(GEO_KEY, "jichun", "xishou",
            RedisGeoCommands.DistanceUnit.KILOMETERS);
        assertNotNull(dist);
        double km = dist.getValue();
        assertTrue(km > 0 && km < 5,
            "jichun ↔ xishou 距离应 > 0 且 < 5km — 实际: " + km + "km");
        log.info("✅ GEODIST jichun↔xishou: {}km", String.format("%.3f", km));
    }

    // ── Test 3: GEORADIUS 500m 内半径搜索 ──

    @Test
    @Order(3)
    void geoRadius_shouldReturnNearbyPointsWithinCircle() {
        Circle circle = new Circle(new Point(120.075338, 30.294845),
            new Distance(0.5, RedisGeoCommands.DistanceUnit.KILOMETERS));
        RedisGeoCommands.GeoRadiusCommandArgs args = RedisGeoCommands.GeoRadiusCommandArgs.newGeoRadiusArgs()
            .includeDistance().includeCoordinates().sortAscending();

        @SuppressWarnings("unchecked")
        GeoResults<RedisGeoCommands.GeoLocation<String>> results =
            (GeoResults<RedisGeoCommands.GeoLocation<String>>) redisTemplate.opsForGeo().radius(GEO_KEY, circle, args);
        assertNotNull(results);

        Set<String> foundNames = new HashSet<>();
        results.getContent().forEach(r -> foundNames.add(r.getContent().getName()));
        assertTrue(foundNames.contains("jichun"), "圆心点 jichun 应在结果里");
        assertTrue(results.getContent().size() >= 1);
        log.info("✅ GEORADIUS 500m: 命中 {} 个点", results.getContent().size());
    }

    // ── Test 4: zCard 验证 GEO key 存在且基数正确（Redis GEO 底层是 zset） ──

    @Test
    @Order(4)
    void geoKey_shouldExistAndHaveCorrectCardinality() {
        assertTrue(Boolean.TRUE.equals(redisTemplate.hasKey(GEO_KEY)), "GEO key 应存在");

        // Redis GEO 底层是 zset，用 zCard 验证元素个数
        Long size = redisTemplate.opsForZSet().size(GEO_KEY);
        assertEquals(5L, size, "GEO zset cardinality 应为 5");
        log.info("✅ GEO zCard: size=5");
    }
}
