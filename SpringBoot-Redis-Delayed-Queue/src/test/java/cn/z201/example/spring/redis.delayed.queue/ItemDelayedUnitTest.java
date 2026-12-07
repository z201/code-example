package cn.z201.example.spring.redis.delayed.queue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ItemDelayedI 延时对象单元测试（实现了 java.util.concurrent.Delayed）
 */
@DisplayName("ItemDelayedI 延时队列元素测试")
class ItemDelayedUnitTest {

    @Test
    @DisplayName("构造器正确初始化字段")
    void constructor_shouldInitializeFields() {
        ItemDelayedI<String> item = new ItemDelayedI<>(100L, 1000L, 2000L);
        assertEquals(100L, item.getDataId());
        assertEquals(1000L, item.getStartTime());
        assertEquals(2000L, item.getExpire());
        assertNull(item.getData());
    }

    @Test
    @DisplayName("setData / getData 可设置泛型数据")
    void setData_getData_shouldWork() {
        ItemDelayedI<String> item = new ItemDelayedI<>(1L, 0L, 0L);
        item.setData("hello");
        assertEquals("hello", item.getData());
    }

    @Test
    @DisplayName("getDelay 返回剩余延时（未过期时 > 0）")
    void getDelay_notExpired_shouldReturnPositive() {
        long futureExpire = System.currentTimeMillis() + 60_000; // 1 分钟后过期
        ItemDelayedI<String> item = new ItemDelayedI<>(1L, 0L, futureExpire);

        long delayMs = item.getDelay(TimeUnit.MILLISECONDS);
        assertTrue(delayMs > 0, "未过期延时应 > 0, 实际: " + delayMs);
        // 容差 200ms
        assertTrue(Math.abs(delayMs - 60_000) < 200);
    }

    @Test
    @DisplayName("getDelay 过期后返回 <= 0")
    void getDelay_expired_shouldReturnNonPositive() {
        long pastExpire = System.currentTimeMillis() - 1000; // 已过期 1 秒
        ItemDelayedI<String> item = new ItemDelayedI<>(1L, 0L, pastExpire);

        long delay = item.getDelay(TimeUnit.MILLISECONDS);
        assertTrue(delay <= 0, "已过期延时应 <= 0, 实际: " + delay);
    }

    @Test
    @DisplayName("getDelay 不同 TimeUnit 转换正确")
    void getDelay_differentTimeUnits_shouldConvert() {
        long futureExpire = System.currentTimeMillis() + 3_000; // 3 秒后
        ItemDelayedI<String> item = new ItemDelayedI<>(1L, 0L, futureExpire);

        long seconds = item.getDelay(TimeUnit.SECONDS);
        long millis = item.getDelay(TimeUnit.MILLISECONDS);
        assertTrue(seconds > 0);
        assertTrue(millis > seconds, "毫秒值应大于秒值");
    }

    @Nested
    @DisplayName("compareTo 比较测试")
    class CompareToTests {

        @Test
        @DisplayName("过期时间越短越靠前（compareTo 返回负数）")
        void compareTo_shorterExpire_comesFirst() {
            long base = System.currentTimeMillis();
            ItemDelayedI<String> shortExpire = new ItemDelayedI<>(1L, 0L, base + 1000);
            ItemDelayedI<String> longExpire = new ItemDelayedI<>(2L, 0L, base + 10000);

            assertTrue(shortExpire.compareTo(longExpire) < 0);
            assertTrue(longExpire.compareTo(shortExpire) > 0);
        }

        @Test
        @DisplayName("相同过期时间 compareTo 返回 0")
        void compareTo_sameExpire_returnsZero() {
            long sameExpire = System.currentTimeMillis() + 5000;
            ItemDelayedI<String> a = new ItemDelayedI<>(1L, 0L, sameExpire);
            ItemDelayedI<String> b = new ItemDelayedI<>(2L, 0L, sameExpire);

            assertEquals(0, a.compareTo(b));
        }
    }

    @Nested
    @DisplayName("equals / hashCode 测试")
    class EqualsAndHashTests {

        @Test
        @DisplayName("相同 dataId 的两个对象 equals 为 true")
        void equals_sameDataId_returnsTrue() {
            ItemDelayedI<String> a = new ItemDelayedI<>(42L, 1000L, 2000L);
            ItemDelayedI<String> b = new ItemDelayedI<>(42L, 999L, 1999L); // 时间不同但 id 相同
            assertEquals(a, b);
            assertEquals(a.hashCode(), b.hashCode());
        }

        @Test
        @DisplayName("不同 dataId 的两个对象 equals 为 false")
        void equals_differentDataId_returnsFalse() {
            ItemDelayedI<String> a = new ItemDelayedI<>(1L, 0L, 0L);
            ItemDelayedI<String> b = new ItemDelayedI<>(2L, 0L, 0L);
            assertNotEquals(a, b);
        }

        @Test
        @DisplayName("equals 自身 / null / 不同类型")
        void equals_selfNullOtherType() {
            ItemDelayedI<String> a = new ItemDelayedI<>(1L, 0L, 0L);
            assertEquals(a, a);
            assertNotEquals(null, a);
            assertNotEquals("not an ItemDelayedI", a);
        }
    }

}
