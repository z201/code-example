package cn.z201.example.spring.redis.delayed.queue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * DelayOrderImpl 延时队列实现类单元测试（使用 Mockito 隔离 Redis）
 */
@DisplayName("DelayOrderImpl Redis 延时队列测试")
@ExtendWith(MockitoExtension.class)
class DelayOrderImplUnitTest {

    @Mock
    private ThreadPoolTaskExecutor threadPoolTaskExecutor;

    @Mock
    private RedisTemplate redisTemplate;

    @Mock
    private ZSetOperations zSetOperations;

    @InjectMocks
    private DelayOrderImpl delayOrder;

    @Test
    @DisplayName("常量 ORDER_DELAY_TIME 值为 1")
    void constant_orderDelayTime() {
        assertEquals(1, DelayOrderImpl.ORDER_DELAY_TIME);
    }

    @Nested
    @DisplayName("addToOrderDelayQueue 测试")
    class AddToOrderDelayQueueTests {

        @Test
        @DisplayName("成功添加返回 true")
        void shouldReturnTrue_whenAddSuccess() {
            ItemDelayedI<OrderBo> item = new ItemDelayedI<>(1L, 1000L, 2000L);
            when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
            when(zSetOperations.add(eq("order:delay"), eq(1L), eq(2000.0))).thenReturn(true);

            boolean result = delayOrder.addToOrderDelayQueue(item);

            assertTrue(result);
            verify(zSetOperations).add("order:delay", 1L, 2000.0);
        }
    }

    @Nested
    @DisplayName("addToDelayQueue 测试（OrderBo 包装）")
    class AddToDelayQueueTests {

        @Test
        @DisplayName("用 OrderBo 构建 ItemDelayed 后添加到 ZSet")
        void shouldWrapOrderAndAdd() {
            when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
            when(zSetOperations.add(eq("order:delay"), anyLong(), anyDouble())).thenReturn(true);

            long now = System.currentTimeMillis();
            OrderBo order = OrderBo.builder()
                    .id(42L)
                    .createTime(now)
                    .orderDeadlineTime(now + 300_000)
                    .build();

            boolean result = delayOrder.addToDelayQueue(order);

            assertTrue(result);
            verify(zSetOperations).add(eq("order:delay"), eq(42L), eq((double)(now + 300_000)));
        }
    }

    @Nested
    @DisplayName("removeToOrderDelayQueue 测试")
    class RemoveTests {

        @Test
        @DisplayName("正常移除调用 ZSet remove")
        void shouldCallRedisRemove() {
            when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
            OrderBo order = OrderBo.builder().id(99L).build();

            delayOrder.removeToOrderDelayQueue(order);

            verify(zSetOperations).remove("order:delay", 99L);
        }

        @Test
        @DisplayName("order 为 null 时跳过移除")
        void shouldSkip_whenOrderNull() {
            delayOrder.removeToOrderDelayQueue(null);
            verifyNoInteractions(redisTemplate);
        }

        @Test
        @DisplayName("order.id 为 null 时跳过移除")
        void shouldSkip_whenOrderIdNull() {
            OrderBo order = OrderBo.builder().build(); // id 未设置
            delayOrder.removeToOrderDelayQueue(order);
            verifyNoInteractions(redisTemplate);
        }
    }

    @Nested
    @DisplayName("size 测试")
    class SizeTests {

        @Test
        @DisplayName("size 应从 Redis ZSet size 获取")
        void shouldReturnRedisZSetSize() {
            when(redisTemplate.opsForZSet()).thenReturn(zSetOperations);
            when(zSetOperations.size("order:delay")).thenReturn(7L);

            Long size = delayOrder.size();

            assertEquals(7L, size);
        }
    }

    @Nested
    @DisplayName("destroy 销毁线程池")
    class DestroyTests {

        @Test
        @DisplayName("destroy 调用 executor.shutdown()")
        void shouldShutdownExecutor() {
            delayOrder.destroy();
            verify(threadPoolTaskExecutor).shutdown();
        }
    }

}
