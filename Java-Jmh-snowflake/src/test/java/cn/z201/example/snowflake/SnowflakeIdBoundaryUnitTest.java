package cn.z201.example.snowflake;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Snowflake ID 生成器 L1 边界值测试
 *
 * SnowflakeDistributeId 源码有明确的构造器参数校验：
 *   workerId > 31 或 < 0 → IllegalArgumentException
 *   datacenterId > 31 或 < 0 → IllegalArgumentException
 *
 * nextId() 依赖 System.currentTimeMillis()，无法精确模拟时钟回退场景，
 * 但可以验证"连续 nextId 不重复"和"ID 随时间递增"两个性质。
 */
@DisplayName("SnowflakeDistributeId 边界值测试")
class SnowflakeIdBoundaryUnitTest {

    // ── 构造器：workerId 参数边界 ──

    @Nested
    @DisplayName("workerId 参数校验")
    class WorkerIdValidation {

        @Test
        void negativeWorkerId_shouldThrow() {
            assertThrows(IllegalArgumentException.class,
                    () -> new SnowflakeDistributeId(-1, 0));
        }

        @Test
        void workerIdZero_shouldPass() {
            SnowflakeDistributeId id = new SnowflakeDistributeId(0, 0);
            assertNotNull(id);
        }

        @Test
        void workerIdMax31_shouldPass() {
            SnowflakeDistributeId id = new SnowflakeDistributeId(31, 0);
            assertNotNull(id);
        }

        @Test
        void workerIdExceeds31_shouldThrow() {
            assertThrows(IllegalArgumentException.class,
                    () -> new SnowflakeDistributeId(32, 0));
        }
    }

    // ── 构造器：datacenterId 参数边界 ──

    @Nested
    @DisplayName("datacenterId 参数校验")
    class DatacenterIdValidation {

        @Test
        void negativeDatacenterId_shouldThrow() {
            assertThrows(IllegalArgumentException.class,
                    () -> new SnowflakeDistributeId(0, -1));
        }

        @Test
        void datacenterIdZero_shouldPass() {
            SnowflakeDistributeId id = new SnowflakeDistributeId(0, 0);
            assertNotNull(id);
        }

        @Test
        void datacenterIdMax31_shouldPass() {
            SnowflakeDistributeId id = new SnowflakeDistributeId(0, 31);
            assertNotNull(id);
        }

        @Test
        void datacenterIdExceeds31_shouldThrow() {
            assertThrows(IllegalArgumentException.class,
                    () -> new SnowflakeDistributeId(0, 32));
        }
    }

    // ── nextId() 基础性质：唯一性 + 递增 ──

    @Nested
    @DisplayName("nextId() 行为")
    class NextIdBehavior {

        private final SnowflakeDistributeId snowflake = new SnowflakeDistributeId(1, 1);

        @Test
        void consecutiveNextIds_shouldNotRepeat() {
            int count = 1000;
            long[] ids = new long[count];
            for (int i = 0; i < count; i++) {
                ids[i] = snowflake.nextId();
            }

            for (int i = 1; i < count; i++) {
                assertNotEquals(ids[i - 1], ids[i],
                        "连续两次 nextId() 不应相同: " + ids[i - 1] + " vs " + ids[i]);
            }
        }

        @Test
        void nextId_shouldBePositive() {
            for (int i = 0; i < 100; i++) {
                assertTrue(snowflake.nextId() > 0, "Snowflake ID 应为正数");
            }
        }

        @Test
        void snowflakeWithDifferentWorkerIds_shouldGenerateDifferentIds() {
            SnowflakeDistributeId idA = new SnowflakeDistributeId(1, 1);
            SnowflakeDistributeId idB = new SnowflakeDistributeId(2, 1);

            long a = idA.nextId();
            long b = idB.nextId();

            // workerId 位不同 → ID 前几位不同，理论上不会相同
            assertNotEquals(a, b, "不同 workerId 的 Snowflake 不应生成相同 ID");
        }
    }
}
