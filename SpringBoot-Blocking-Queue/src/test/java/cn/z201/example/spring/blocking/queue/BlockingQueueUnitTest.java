package cn.z201.example.spring.blocking.queue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.PriorityBlockingQueue;

import static org.junit.jupiter.api.Assertions.*;

/**
 * BlockingQueue 单元测试（纯 JDK 并发工具测试，不启动 Spring Context）
 *
 * @author z201
 */
@DisplayName("BlockingQueue 阻塞队列测试")
class BlockingQueueUnitTest {

    // ──── BlockingDto 测试 ────

    @Test
    @DisplayName("BlockingDto.compareTo 按 id 排序")
    void blockingDto_compareTo_shouldOrderById() {
        BlockingDto a = new BlockingDto(10L);
        BlockingDto b = new BlockingDto(20L);
        assertTrue(a.compareTo(b) < 0, "id 10 应小于 id 20");
        assertTrue(b.compareTo(a) > 0);
        assertEquals(0, a.compareTo(new BlockingDto(10L)));
    }

    @Test
    @DisplayName("BlockingDto 可放入 PriorityBlockingQueue")
    void blockingDto_shouldWorkWithPriorityQueue() {
        PriorityBlockingQueue<BlockingDto> pq = new PriorityBlockingQueue<>();
        pq.add(new BlockingDto(30L));
        pq.add(new BlockingDto(10L));
        pq.add(new BlockingDto(20L));

        assertEquals(10L, pq.poll().getId(), "PriorityBlockingQueue 应按 compareTo 排序");
        assertEquals(20L, pq.poll().getId());
        assertEquals(30L, pq.poll().getId());
    }

    // ──── ArrayBlockingQueue 测试 ────

    @Test
    @DisplayName("ArrayBlockingQueue 满时 put 阻塞，offer 失败")
    void arrayBlockingQueue_shouldBlockWhenFull() throws InterruptedException {
        ArrayBlockingQueue<String> queue = new ArrayBlockingQueue<>(2);
        assertTrue(queue.offer("A"));
        assertTrue(queue.offer("B"));
        assertFalse(queue.offer("C"), "队列已满 offer 应返回 false");
        assertEquals(2, queue.size());
    }

    @Test
    @DisplayName("ArrayBlockingQueue 空时 poll 返回 null")
    void arrayBlockingQueue_emptyPoll() {
        ArrayBlockingQueue<String> queue = new ArrayBlockingQueue<>(5);
        assertNull(queue.poll(), "空队列 poll 应返回 null");
    }

    // ──── LinkedBlockingQueue 测试 ────

    @Test
    @DisplayName("LinkedBlockingQueue 无界 add")
    void linkedBlockingQueue_shouldAddMany() throws InterruptedException {
        LinkedBlockingQueue<Integer> queue = new LinkedBlockingQueue<>();
        for (int i = 0; i < 1000; i++) {
            queue.add(i);
        }
        assertEquals(1000, queue.size());
        assertEquals(Integer.valueOf(0), queue.poll());
    }

    @Test
    @DisplayName("LinkedBlockingQueue 空时 take 阻塞")
    void linkedBlockingQueue_take_shouldBlock() throws InterruptedException {
        LinkedBlockingQueue<String> queue = new LinkedBlockingQueue<>();
        // poll 带超时，空时返回 null（不会抛 TimeoutException，只是超时返回 null）
        assertNull(queue.poll(100, java.util.concurrent.TimeUnit.MILLISECONDS));
    }

    // ──── PriorityBlockingQueue 测试 ────

    @Test
    @DisplayName("PriorityBlockingQueue 按自然顺序优先取小值")
    void priorityBlockingQueue_shouldOrder() {
        PriorityBlockingQueue<Integer> pq = new PriorityBlockingQueue<>();
        pq.add(5); pq.add(1); pq.add(4); pq.add(2); pq.add(3);

        for (int i = 1; i <= 5; i++) {
            assertEquals(Integer.valueOf(i), pq.poll());
        }
        assertTrue(pq.isEmpty());
    }

    @Test
    @DisplayName("PriorityBlockingQueue.contains 判断去重")
    void priorityBlockingQueue_contains() {
        PriorityBlockingQueue<BlockingDto> pq = new PriorityBlockingQueue<>();
        BlockingDto dto = new BlockingDto(42L);
        pq.add(dto);
        assertTrue(pq.contains(dto), "刚加入应包含");
        assertTrue(pq.contains(new BlockingDto(42L)), "同 id 不同对象应 equals 相等");
    }

    // ──── 生产者-消费者模式 ────

    @Test
    @DisplayName("ArrayBlockingQueue 生产者-消费者协作")
    void producerConsumer_shouldCooperate() throws InterruptedException {
        ArrayBlockingQueue<Integer> queue = new ArrayBlockingQueue<>(10);
        java.util.List<Integer> consumed = new java.util.concurrent.CopyOnWriteArrayList<>();

        // 生产者
        Thread producer = new Thread(() -> {
            for (int i = 1; i <= 5; i++) {
                try { queue.put(i); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            }
        });

        // 消费者
        Thread consumer = new Thread(() -> {
            try {
                for (int i = 1; i <= 5; i++) {
                    consumed.add(queue.take());
                }
            } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        });

        producer.start();
        consumer.start();
        producer.join(3000);
        consumer.join(3000);

        assertEquals(java.util.Arrays.asList(1, 2, 3, 4, 5), consumed);
    }
}
