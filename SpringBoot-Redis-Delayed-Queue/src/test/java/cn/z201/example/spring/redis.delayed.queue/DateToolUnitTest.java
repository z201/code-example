package cn.z201.example.spring.redis.delayed.queue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DateTool 日期工具类单元测试
 */
@DisplayName("DateTool 日期工具类测试")
class DateToolUnitTest {

    @Test
    @DisplayName("currentTimeMillis 返回非空且合理的时间戳")
    void currentTimeMillis_shouldReturnValidTimestamp() {
        Long now = DateTool.currentTimeMillis();
        assertNotNull(now);
        // 2020-01-01 时间戳约 1577836800000，当前时间应大于此值
        assertTrue(now > 1577836800000L, "时间戳应大于 2020-01-01");
        // 未来 10 年上限 2036 年
        assertTrue(now < 2100000000000L, "时间戳应小于 2036 年");
    }

    @Test
    @DisplayName("localDateTime 返回非空 LocalDateTime")
    void localDateTime_shouldReturnValidLocalDateTime() {
        LocalDateTime result = DateTool.localDateTime();
        assertNotNull(result);
        // 年份合理范围
        int year = result.getYear();
        assertTrue(year >= 2023 && year <= 2030, "年份应在合理范围内: " + year);
    }

    @Test
    @DisplayName("conversionNowFormat 返回 yyyy-MM-dd HH:mm:ss 格式字符串")
    void conversionNowFormat_shouldReturnFormattedString() {
        String formatted = DateTool.conversionNowFormat();
        assertNotNull(formatted);
        // 格式校验：yyyy-MM-dd HH:mm:ss，长度固定 19
        assertEquals(19, formatted.length());
        // 年份部分四位数字
        assertTrue(formatted.matches("\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}"),
                "格式应为 yyyy-MM-dd HH:mm:ss");
    }

    @Test
    @DisplayName("conversionFormat 时间戳转格式化字符串")
    void conversionFormat_shouldReturnFormattedString() {
        // 2024-01-15 10:30:00 的时间戳（东八区）
        long timestamp = 1705285800000L;
        String formatted = DateTool.conversionFormat(timestamp);
        assertNotNull(formatted);
        assertEquals("2024-01-15 10:30:00", formatted);
    }

    @Test
    @DisplayName("conversion 时间戳转 LocalDateTime")
    void conversion_timestampToLocalDateTime() {
        long timestamp = 1705285800000L; // 2024-01-15 10:30:00
        LocalDateTime result = DateTool.conversion(timestamp);
        assertNotNull(result);
        assertEquals(2024, result.getYear());
        assertEquals(1, result.getMonthValue());
        assertEquals(15, result.getDayOfMonth());
        assertEquals(10, result.getHour());
        assertEquals(30, result.getMinute());
    }

    @Test
    @DisplayName("conversion LocalDateTime 转时间戳（双向转换一致性）")
    void conversion_localDateTimeToTimestamp_roundTrip() {
        long originalTs = 1705285800000L;
        LocalDateTime ldt = DateTool.conversion(originalTs);
        long back = DateTool.conversion(ldt);
        assertEquals(originalTs, back, "时间戳转换应保持一致");
    }

    @Test
    @DisplayName("eqDay 同一天返回 true")
    void eqDay_sameDay_returnsTrue() {
        LocalDateTime a = LocalDateTime.of(2024, 6, 15, 8, 0, 0);
        LocalDateTime b = LocalDateTime.of(2024, 6, 15, 23, 59, 59);
        assertTrue(DateTool.eqDay(a, b));
    }

    @Test
    @DisplayName("eqDay 不同天返回 false")
    void eqDay_differentDay_returnsFalse() {
        LocalDateTime a = LocalDateTime.of(2024, 6, 15, 23, 59, 59);
        LocalDateTime b = LocalDateTime.of(2024, 6, 16, 0, 0, 0);
        assertFalse(DateTool.eqDay(a, b));
    }

    @Test
    @DisplayName("eqDay 不同年同月份同日期返回 false")
    void eqDay_differentYear_returnsFalse() {
        LocalDateTime a = LocalDateTime.of(2023, 6, 15, 12, 0);
        LocalDateTime b = LocalDateTime.of(2024, 6, 15, 12, 0);
        assertFalse(DateTool.eqDay(a, b));
    }

}
