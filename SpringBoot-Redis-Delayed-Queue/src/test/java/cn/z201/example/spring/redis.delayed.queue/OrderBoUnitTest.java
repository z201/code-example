package cn.z201.example.spring.redis.delayed.queue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * OrderBo 订单 POJO 测试（Lombok Builder）
 */
@DisplayName("OrderBo 订单对象测试")
class OrderBoUnitTest {

    @Test
    @DisplayName("Builder 正确构建对象")
    void builder_shouldConstructFields() {
        long now = System.currentTimeMillis();
        OrderBo order = OrderBo.builder()
                .id(12345L)
                .createTime(now)
                .orderDeadlineTime(now + 300_000)
                .build();

        assertEquals(12345L, order.getId());
        assertEquals(now, order.getCreateTime());
        assertEquals(now + 300_000, order.getOrderDeadlineTime());
    }

    @Test
    @DisplayName("Builder 构建后 getter 正确返回字段")
    void getter_shouldReturnBuilderValues() {
        OrderBo order = OrderBo.builder()
                .id(99L)
                .createTime(1000L)
                .orderDeadlineTime(2000L)
                .build();

        assertEquals(99L, order.getId());
        assertEquals(1000L, order.getCreateTime());
        assertEquals(2000L, order.getOrderDeadlineTime());
    }

    @Test
    @DisplayName("Builder 可只设置部分字段（其余保持 null）")
    void builder_partialFields_shouldLeaveUnsetNull() {
        OrderBo order = OrderBo.builder().id(7L).build();
        assertEquals(7L, order.getId());
        assertNull(order.getCreateTime());
        assertNull(order.getOrderDeadlineTime());
    }

}
