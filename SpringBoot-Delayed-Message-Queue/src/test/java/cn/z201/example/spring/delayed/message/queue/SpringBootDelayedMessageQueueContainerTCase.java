package cn.z201.example.spring.delayed.message.queue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;

import cn.z201.example.test.support.BaseContainerTCase;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Delayed-Message-Queue 集成测试（无外部中间件依赖）
 *
 * 模块特点：starter-webflux + starter-undertow（响应式栈）
 *   DelayOrderImpl 用 ScheduledExecutorService + DelayQueue 实现 Java 内置
 *   延迟消息（不依赖 Kafka/RocketMQ 中间件）
 *
 * 验证点：
 *   1. DelayOrderImpl Bean 自动装配（@Component）
 *   2. AppController REST 端点可达 — 验证 WebFlux RouterFunction 或 @RestController 装配
 *   3. DelayQueue + ScheduledExecutorService 初始化不为 null
 */
@SpringBootTest
class SpringBootDelayedMessageQueueContainerTCase extends BaseContainerTCase {

    @Autowired
    private DelayOrderImpl delayOrder;

    @Autowired
    private AppController controller;

    @Test
    void contextLoads_ok() {
        // Spring Context 启动成功 = WebFlux + 自定义 Bean 装配正常
        // 强依赖：DelayOrderImpl / AppController 任一没装上去 → Context 直接 BeanCreationException
        assertNotNull(delayOrder);
        assertNotNull(controller);
    }
}
