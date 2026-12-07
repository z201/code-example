package cn.z201.example.spring.scheduling.tasks;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.scheduling.annotation.Scheduled;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import cn.z201.example.test.support.BaseContainerTCase;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Scheduling-Tasks 集成测试（无中间件依赖）
 *
 * 验证点：
 *   1. Spring Context 启动成功 — @EnableScheduling 启用定时调度 + @Component 扫描 ScheduleTasks
 *   2. ScheduleTasks Bean 被注入 — 容器装配正确
 *   3. 4 个 @Scheduled 方法全部注册 — Spring TaskScheduler 能扫描到
 *      （间隔都是分钟级（fixedDelay=60s / cron=整点），ContainerTCase 不等实际触发，验证注解存在即可）
 *
 * 与单元测试 SpringBootSchedulingTasksUnitTest 的区别：
 *   UnitTest: new ScheduleTasks() 直接调方法 + 反射读注解
 *   ContainerTCase: 启动完整容器，验证 @EnableScheduling + @ComponentScan + TaskScheduler 装配
 *
 * 运行：mvn -pl SpringBoot-Scheduling-Tasks failsafe:integration-test -Dspring.profiles.active=test
 */
@SpringBootTest
class SpringBootSchedulingTasksContainerTCase extends BaseContainerTCase {

    @Autowired
    private ScheduleTasks scheduleTasks;

    // ── 1. Context + Bean 装配 ──

    @Test
    void contextLoads_ok() {
        // @EnableScheduling 在 AppApplication 上
        assertNotNull(scheduleTasks, "ScheduleTasks Bean 应被 Spring 注入");
    }

    // ── 2. 4 个 @Scheduled 方法注册验证 ──

    @Test
    void scheduleTasks_hasFourScheduledMethods() {
        List<String> scheduledMethods = Arrays.stream(ScheduleTasks.class.getDeclaredMethods())
                .filter(m -> m.isAnnotationPresent(Scheduled.class))
                .map(Method::getName)
                .collect(Collectors.toList());

        assertEquals(4, scheduledMethods.size(),
                "ScheduleTasks 应有 4 个 @Scheduled 方法（testFixDelay/testFixedRate/testInitialDelay/testCron），实际: " + scheduledMethods);
        assertTrue(scheduledMethods.contains("testFixDelay"), "缺少 testFixDelay");
        assertTrue(scheduledMethods.contains("testFixedRate"), "缺少 testFixedRate");
        assertTrue(scheduledMethods.contains("testInitialDelay"), "缺少 testInitialDelay");
        assertTrue(scheduledMethods.contains("testCron"), "缺少 testCron");
    }

    @Test
    void scheduled_annotations_haveValidParams() {
        // 验证每个 @Scheduled 至少配置了一种触发方式（fixedDelay / fixedRate / cron / initialDelay）
        for (Method m : ScheduleTasks.class.getDeclaredMethods()) {
            Scheduled ann = m.getAnnotation(Scheduled.class);
            if (ann == null) continue;

            boolean hasTrigger = ann.fixedDelay() > 0 || ann.fixedRate() > 0
                    || !ann.cron().isEmpty() || ann.initialDelay() >= 0;
            assertTrue(hasTrigger, "@Scheduled(" + m.getName() + ") 未配置任何触发参数");
        }
    }
}
