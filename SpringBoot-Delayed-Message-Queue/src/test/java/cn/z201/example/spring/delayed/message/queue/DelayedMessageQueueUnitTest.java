package cn.z201.example.spring.delayed.message.queue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.concurrent.DelayQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 延迟消息队列单元测试（纯逻辑，不启动 Spring Context）
 *
 * @author z201
 */
@DisplayName("DelayQueue 延迟消息队列测试")
class DelayedMessageQueueUnitTest {

    // ──── DateTool 测试 ────

    @Test
    @DisplayName("DateTool.currentTimeMillis 返回当前毫秒")
    void currentTimeMillis_shouldReturnNow() {
        long before = System.currentTimeMillis();
        long now = DateTool.currentTimeMillis();
        long after = System.currentTimeMillis();
        assertTrue(now >= before && now <= after, "应在当前时间区间内");
    }

    @Test
    @DisplayName("DateTool.localDateTime 返回当前日期时间")
    void localDateTime_shouldReturnToday() {
        LocalDateTime now = DateTool.localDateTime();
        LocalDateTime today = LocalDateTime.now();
        assertEquals(today.toLocalDate(), now.toLocalDate());
    }

    @Test
    @DisplayName("DateTool.conversion 毫秒 ↔ LocalDateTime 互转")
    void conversion_shouldRoundTrip() {
        LocalDateTime original = LocalDateTime.of(2025, 6, 15, 10, 30, 45);
        long millis = DateTool.conversion(original);
        LocalDateTime back = DateTool.conversion(millis);
        assertEquals(original, back);
    }

    @Test
    @DisplayName("DateTool.eqDay 判断同一天")
    void eqDay_shouldCompare() {
        LocalDateTime a = LocalDateTime.of(2025, 6, 15, 9, 0);
        LocalDateTime b = LocalDateTime.of(2025, 6, 15, 23, 59);
        LocalDateTime c = LocalDateTime.of(2025, 6, 16, 0, 0);
        assertTrue(DateTool.eqDay(a, b), "同一天不同时间应相等");
        assertFalse(DateTool.eqDay(a, c), "不同天应不等");
    }

    // ──── ItemDelayedI 测试 ────

    @Test
    @DisplayName("ItemDelayedI.getDelay 未过期返回正值")
    void getDelay_notExpired_shouldReturnPositive() {
        long now = System.currentTimeMillis();
        ItemDelayedI<String> item = new ItemDelayedI<>(1L, now, now + 60_000);
        item.setData("test-data");
        assertTrue(item.getDelay(TimeUnit.MILLISECONDS) > 0, "60 秒后过期应返回正值");
    }

    @Test
    @DisplayName("ItemDelayedI.getDelay 已过期返回负值")
    void getDelay_expired_shouldReturnNegative() {
        long now = System.currentTimeMillis();
        ItemDelayedI<String> item = new ItemDelayedI<>(2L, now - 60_000, now - 30_000);
        assertTrue(item.getDelay(TimeUnit.MILLISECONDS) < 0, "已过期应返回负值");
    }

    @Test
    @DisplayName("ItemDelayedI.equals 按 dataId 判断")
    void equals_shouldUseDataId() {
        long now = System.currentTimeMillis();
        ItemDelayedI<String> a = new ItemDelayedI<>(1L, now, now + 60_000);
        ItemDelayedI<String> b = new ItemDelayedI<>(1L, now, now + 120_000); // 过期时间不同但 dataId 相同
        ItemDelayedI<String> c = new ItemDelayedI<>(2L, now, now + 60_000);
        assertEquals(a, b, "同 dataId 应相等");
        assertNotEquals(a, c, "不同 dataId 应不等");
    }

    @Test
    @DisplayName("ItemDelayedI.compareTo 过期短的排在前面")
    void compareTo_earlierExpire_shouldComeFirst() {
        long now = System.currentTimeMillis();
        ItemDelayedI<String> soon = new ItemDelayedI<>(1L, now, now + 1_000);
        ItemDelayedI<String> later = new ItemDelayedI<>(2L, now, now + 60_000);
        assertTrue(soon.compareTo(later) < 0, "1 秒过期应排在 60 秒过期前面");
    }

    // ──── DelayQueue 集成测试（不启动 Spring）────

    @Test
    @DisplayName("DelayQueue 按过期顺序取出")
    void delayQueue_shouldTakeInExpireOrder() throws InterruptedException {
        DelayQueue<ItemDelayedI<String>> queue = new DelayQueue<>();
        long now = System.currentTimeMillis();

        queue.add(new ItemDelayedI<>(1L, now, now + 30_000));
        queue.add(new ItemDelayedI<>(2L, now, now + 5_000));  // 最先过期
        queue.add(new ItemDelayedI<>(3L, now, now + 60_000));

        // 等第一个过期
        Thread.sleep(6_000);
        ItemDelayedI<String> first = queue.poll(1, TimeUnit.SECONDS);
        assertNotNull(first, "应取到第一个过期的");
        assertEquals(Long.valueOf(2L), first.getDataId());
    }

    // ──── OrderBo 测试 ────

    @Test
    @DisplayName("OrderBo builder 构建正确")
    void orderBo_builder_shouldBuild() {
        OrderBo order = OrderBo.builder()
                .id(100L)
                .createTime(1_000_000L)
                .orderDeadlineTime(2_000_000L)
                .build();
        assertEquals(Long.valueOf(100L), order.getId());
        assertEquals(1_000_000L, order.getCreateTime());
        assertEquals(2_000_000L, order.getOrderDeadlineTime());
    }
}
