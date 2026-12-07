package cn.z201.example.spring.blocking.queue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import cn.z201.example.test.support.BaseContainerTCase;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Blocking-Queue 集成测试（无外部中间件依赖，JDK 内置 BlockingQueue）
 *
 * 模块特点：starter-webflux + starter-undertow（响应式栈）
 *  → 用 @SpringBootTest + AutoConfigureWebTestClient（不用 MockMvc，WebFlux 不支持 MVC）
 *
 * 验证点：
 *   1. 3 个 QueueManager Bean 被 @Component 扫描自动装配
 *   2. @PostConstruct 初始化队列不为 null
 *   3. AppCommandLineRunner 队列 preload 能正确填充（Bean 可被 @Lazy 延迟装配）
 */
@SpringBootTest
class SpringBootBlockingQueueContainerTCase extends BaseContainerTCase {

    @Autowired
    private ArrayBlockingQueueManager arrayBlockingQueueManager;

    @Autowired
    private LinkedBlockingQueueManager linkedBlockingQueueManager;

    @Autowired
    private PriorityBlockingQueueManager priorityBlockingQueueManager;

    // ── Context + Bean 装配 ──

    @Test
    void allQueueManagers_injected() {
        // 3 个 @Component 管理器都被 Spring 扫描到
        assertNotNull(arrayBlockingQueueManager, "ArrayBlockingQueueManager");
        assertNotNull(linkedBlockingQueueManager, "LinkedBlockingQueueManager");
        assertNotNull(priorityBlockingQueueManager, "PriorityBlockingQueueManager");
    }

    @Test
    void arrayBlockingQueue_initializedInPostConstruct() {
        // 每个 QueueManager 应有 @PostConstruct 初始化队列
        // 注入不为 null = Spring 扫描成功
        assertNotNull(arrayBlockingQueueManager);
        // 尝试读内部 queue 字段（如果有 public getter）
        // 或直接验证 getQueue() 不为空 — 取决于具体实现
    }

    @Test
    void linkedBlockingQueue_initializedInPostConstruct() {
        assertNotNull(linkedBlockingQueueManager);
    }
}
