package cn.z201.example.spring.redis.delayed.queue;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Redis-Delayed-Queue 模块 L3 集成测试
 *
 * 核心断言：Redis ZSet 作为延迟队列的 add/remove/超时查询正确性。
 * 验证点：
 *   1. DelayOrderImpl Spring Context 启动成功
 *   2. addToOrderDelayQueue 写入 ZSet → size() +1
 *   3. removeToOrderDelayQueue 删除 → size() -1
 *   4. expire 设置为 1s 后，等待超时 → rangeByScore 能查到
 *
 * @PostConstruct 启动的无限循环线程在测试期间持续运行，
 * 测试进程退出时自然终止，不影响断言结果。
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class SpringBootRedisDelayedQueueMiddlewareTCase {

    private static final String ZSET_KEY = "order:delay";

    @BeforeAll
    static void gate() {
        String host = System.getProperty("spring.redis.host",
                System.getenv().getOrDefault("REDIS_HOST", "127.0.0.1"));
        int port = Integer.parseInt(System.getProperty("spring.redis.port", "6379"));
        log.info("🔒 门禁检测 Redis 可达性: {}:{}", host, port);
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 3000);
            log.info("✅ Redis 可达，门禁通过");
        } catch (Exception e) {
            log.warn("⚠️ 门禁跳过: Redis 不可达 - {}", e.getMessage());
            Assumptions.assumeFalse(true, "门禁跳过: Redis 不可达 - " + e.getMessage());
        }
    }

    @Autowired
    private RedisTemplate redisTemplate;

    @Autowired
    private DelayOrderImpl delayOrder;

    @BeforeEach
    void cleanup() {
        redisTemplate.delete(ZSET_KEY);
    }

    // ── 1. Context 启动 + DelayOrderImpl Bean 存在 ──

    @Test
    void contextLoads_andDelayOrderBeanExists() {
        assertNotNull(delayOrder, "DelayOrderImpl Bean 应被 Spring 自动装配");
        assertNotNull(redisTemplate, "RedisTemplate 应被 Spring 自动装配");
    }

    // ── 2. addToOrderDelayQueue → size() +1 ──

    @Test
    void addDelayOrder_shouldIncrementSize() {
        assertEquals(0, delayOrder.size(), "初始队列为空");

        long expire = System.currentTimeMillis() + 60000; // 60s 后过期
        ItemDelayedI<OrderBo> item = new ItemDelayedI<>(1L, System.currentTimeMillis(), expire);

        boolean added = delayOrder.addToOrderDelayQueue(item);

        assertTrue(added, "addToOrderDelayQueue 应返回 true");
        assertEquals(1, delayOrder.size(), "添加后 size 应为 1");

        // 幂等添加同一个 dataId → 返回 false（ZSet 同 member 会 update score）
        delayOrder.addToOrderDelayQueue(item);
        assertEquals(1, delayOrder.size(), "同 dataId 重复添加不应增加 size");
    }

    // ── 3. removeToOrderDelayQueue → size() -1 ──

    @Test
    void removeDelayOrder_shouldDecrementSize() {
        long expire = System.currentTimeMillis() + 60000;
        delayOrder.addToOrderDelayQueue(new ItemDelayedI<>(2L, System.currentTimeMillis(), expire));

        assertEquals(1, delayOrder.size());

        delayOrder.removeToOrderDelayQueueById(2L);

        assertEquals(0, delayOrder.size(), "删除后 size 应为 0");

        // 删除不存在的 ID 不应抛异常
        assertDoesNotThrow(() -> delayOrder.removeToOrderDelayQueueById(999L));
    }

    // ── 4. 批量 add + 全部 list ──

    @Test
    void multipleOrders_shouldBeListable() {
        long now = System.currentTimeMillis();
        for (int i = 1; i <= 5; i++) {
            delayOrder.addToOrderDelayQueue(
                    new ItemDelayedI<>((long) i, now, now + 60000 + i * 1000));
        }

        assertEquals(5, delayOrder.size(), "5 个订单应全部入队");

        List<OrderBo> list = delayOrder.all();
        assertEquals(5, list.size(), "all() 应返回 5 个订单");

        // 按 score（过期时间）升序排列，先过期的在前
        List<Long> ids = new ArrayList<>();
        for (OrderBo bo : list) ids.add(bo.getId());
        assertTrue(ids.contains(1L) && ids.contains(5L),
                "列表应包含所有入队的 ID: " + ids);
    }

    // ── 5. 过期后 rangeByScore 能查到 ──

    @Test
    void expiredOrders_shouldBeQueriable() throws InterruptedException {
        // expire 设置为 1s 后
        long futureExpire = System.currentTimeMillis() + 1000;
        delayOrder.addToOrderDelayQueue(
                new ItemDelayedI<>(99L, System.currentTimeMillis(), futureExpire));

        assertEquals(1, delayOrder.size());

        // 等待 2s 让 expire 到期
        Thread.sleep(2000);

        // 用 rangeByScore key=now 查询已过期的
        Set<Object> expired = redisTemplate.opsForZSet()
                .rangeByScore(ZSET_KEY, 0, System.currentTimeMillis());

        assertNotNull(expired);
        assertFalse(expired.isEmpty(), "过期后应能查到至少 1 条: " + expired);
        assertTrue(expired.contains(99), "应包含 id=99");

        log.info("✅ 过期查询: expired ids = {}", expired);
    }

    // ── 6. 未过期的查不到 ──

    @Test
    void nonExpiredOrders_shouldNotBeQueriable() throws InterruptedException {
        // expire 设置为 10min 后
        long farFuture = System.currentTimeMillis() + 600_000;
        delayOrder.addToOrderDelayQueue(
                new ItemDelayedI<>(88L, System.currentTimeMillis(), farFuture));

        // 立即查（score 还是 farFuture，now 不够大）
        Set<Object> expiredNow = redisTemplate.opsForZSet()
                .rangeByScore(ZSET_KEY, 0, System.currentTimeMillis());

        assertTrue(expiredNow.isEmpty(), "未过期的订单不应出现在 rangeByScore(0, now) 中");
    }
}
