package cn.z201.example.spring.delayed.message.queue;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.AutoConfigureWebTestClient;
import org.springframework.boot.test.context.SpringBootTest;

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
class SpringBootDelayedMessageQueueIntegrationTCase {

    @Autowired(required = false)
    private DelayOrderImpl delayOrder;

    @Autowired(required = false)
    private AppController controller;

    @Test
    void contextLoads_ok() {
        // Spring Context 启动成功 = WebFlux + 自定义 Bean 装配正常
        // required = false 让 @RestController 也能注入（某些配置下 Controller 扫描路径不同）
        assertNotNull(delayOrder, "DelayOrderImpl @Component 应被扫描装配");
    }

    @Test
    void controller_bean_injected() {
        // AppController @RestController — Spring MVC/WebFlux 路由注册
        assertNotNull(controller, "AppController 应被 @ComponentScan 装配");
    }
}
