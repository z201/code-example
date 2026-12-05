package cn.z201.example.spring.scheduling.tasks;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Scheduling-Tasks 模块单元测试
 * 测 ScheduleTasks 定时任务方法（不启动 Spring，直接 new 调用）
 */
@DisplayName("SpringBoot-Scheduling-Tasks 模块测试")
class SpringBootSchedulingTasksUnitTest {

    private final String DATE_PATTERN_S = "yyyy-MM-dd HH:mm:ss";

    @Nested
    @DisplayName("ScheduleTasks 定时方法调用测试")
    class ScheduleTaskMethodsTests {

        private ScheduleTasks tasks = new ScheduleTasks();

        @Test
        @DisplayName("testFixDelay 不抛异常")
        void testFixDelay_shouldNotThrow() {
            assertDoesNotThrow(() -> tasks.testFixDelay());
        }

        @Test
        @DisplayName("testFixedRate 不抛异常")
        void testFixedRate_shouldNotThrow() {
            assertDoesNotThrow(() -> tasks.testFixedRate());
        }

        @Test
        @DisplayName("testInitialDelay 不抛异常")
        void testInitialDelay_shouldNotThrow() {
            assertDoesNotThrow(() -> tasks.testInitialDelay());
        }

        @Test
        @DisplayName("testCron 不抛异常")
        void testCron_shouldNotThrow() {
            assertDoesNotThrow(() -> tasks.testCron());
        }
    }

    @Nested
    @DisplayName("ScheduleTasks 反射测试内部时间格式化方法")
    class ReflectionTests {

        private ScheduleTasks tasks = new ScheduleTasks();

        @Test
        @DisplayName("conversionNowFormat 返回合法时间格式字符串")
        void conversionNowFormat_shouldReturnValidFormat() throws Exception {
            Method m = ScheduleTasks.class.getDeclaredMethod("conversionNowFormat");
            m.setAccessible(true);

            String formatted = (String) m.invoke(tasks);
            assertNotNull(formatted);
            assertEquals(19, formatted.length());

            // 解析成功
            LocalDateTime parsed = LocalDateTime.parse(formatted, DateTimeFormatter.ofPattern(DATE_PATTERN_S));
            assertNotNull(parsed);
        }

        @Test
        @DisplayName("currentTimeMillis 返回当前时间戳（合理范围）")
        void currentTimeMillis_shouldReturnValidTimestamp() throws Exception {
            Method m = ScheduleTasks.class.getDeclaredMethod("currentTimeMillis");
            m.setAccessible(true);

            Long timestamp = (Long) m.invoke(tasks);
            assertNotNull(timestamp);
            assertTrue(timestamp > 1577836800000L, "时间戳应大于 2020-01-01");
            assertTrue(timestamp < 2100000000000L, "时间戳应小于 2036 年");
        }

        @Test
        @DisplayName("时间戳与 LocalDateTime 互转后与当前时间一致")
        void timeConsistency() throws Exception {
            Method nowMethod = ScheduleTasks.class.getDeclaredMethod("currentTimeMillis");
            nowMethod.setAccessible(true);
            long ts = (Long) nowMethod.invoke(tasks);

            Method fmtMethod = ScheduleTasks.class.getDeclaredMethod("conversionNowFormat");
            fmtMethod.setAccessible(true);
            String formatted = (String) fmtMethod.invoke(tasks);

            LocalDateTime parsed = LocalDateTime.parse(formatted,
                    DateTimeFormatter.ofPattern(DATE_PATTERN_S));
            long parsedTs = parsed.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli();

            // 格式化精度只到秒，所以允许 1 秒误差
            assertTrue(Math.abs(ts - parsedTs) < 2000,
                    "原始时间戳与格式化后时间戳应基本一致");
        }
    }

    @Nested
    @DisplayName("@Scheduled 注解属性校验")
    class ScheduledAnnotationTests {

        @Test
        @DisplayName("testFixDelay 使用 fixedDelay=60000")
        void testFixDelay_fixedDelay60000() throws Exception {
            Method m = ScheduleTasks.class.getDeclaredMethod("testFixDelay");
            org.springframework.scheduling.annotation.Scheduled scheduled =
                    m.getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
            assertNotNull(scheduled);
            assertEquals(60000, scheduled.fixedDelay());
        }

        @Test
        @DisplayName("testFixedRate 使用 fixedRate=60000")
        void testFixedRate_fixedRate60000() throws Exception {
            Method m = ScheduleTasks.class.getDeclaredMethod("testFixedRate");
            org.springframework.scheduling.annotation.Scheduled scheduled =
                    m.getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
            assertNotNull(scheduled);
            assertEquals(60000, scheduled.fixedRate());
        }

        @Test
        @DisplayName("testInitialDelay 使用 initialDelay=180000, fixedRate=5000")
        void testInitialDelay_values() throws Exception {
            Method m = ScheduleTasks.class.getDeclaredMethod("testInitialDelay");
            org.springframework.scheduling.annotation.Scheduled scheduled =
                    m.getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
            assertNotNull(scheduled);
            assertEquals(180000, scheduled.initialDelay());
            assertEquals(5000, scheduled.fixedRate());
        }

        @Test
        @DisplayName("testCron 使用 cron 表达式 '0 0/1 * * * ?'")
        void testCron_expression() throws Exception {
            Method m = ScheduleTasks.class.getDeclaredMethod("testCron");
            org.springframework.scheduling.annotation.Scheduled scheduled =
                    m.getAnnotation(org.springframework.scheduling.annotation.Scheduled.class);
            assertNotNull(scheduled);
            assertEquals("0 0/1 * * * ?", scheduled.cron());
        }
    }

}
