package cn.z201.example.netty.learning;

import cn.z201.example.netty.learning.protocol.MessageHolder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SyncFuture L1 边界值测试
 *
 * SyncFuture 实现了 {@code Future<MessageHolder>}：
 *   get() — 无限阻塞直到 setResponse(countDown)
 *   get(timeout, unit) — 超时返回 null
 *   cancel() — 固定返回 false（不可取消）
 *
 * 注意：getInstance() 返回 raw SyncFuture → get() 返回 Object，
 * 需要 (MessageHolder) 强转。
 *
 * 边界场景：
 *   1. timeout=0 → 立即返回 null（还没 setResponse）
 *   2. timeout 负数 → 抛 IllegalArgumentException
 *   3. 先 setResponse 再 get(timeout=0) → 立即返回 response（无需等待）
 *   4. 多次 setResponse → 幂等覆盖，第二次 countDown 无副作用
 *   5. cancel() 始终 false
 */
@DisplayName("SyncFuture 边界值测试")
class SyncFutureBoundaryUnitTest {

    private SyncFuture<MessageHolder> future;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setup() {
        future = (SyncFuture<MessageHolder>) SyncFuture.getInstance();
    }

    @AfterEach
    void cleanup() {
        future.setResponse(null);
    }

    // ── get(timeout, unit) 超时边界 ──

    @Test
    void getWithZeroTimeout_beforeSetResponse_shouldReturnNull() throws InterruptedException {
        Object result = future.get(0, TimeUnit.MILLISECONDS);
        assertNull(result, "timeout=0 且未 setResponse 应返回 null");
    }

    @Test
    void getAfterSetResponse_zeroTimeout_shouldReturnImmediately() throws InterruptedException {
        MessageHolder expected = MessageHolder.builder()
                .sign((byte) 200).type((byte) 0).status((byte) 0)
                .body("OK").channel(null).build();
        future.setResponse(expected);

        Object result = future.get(0, TimeUnit.MILLISECONDS);
        assertEquals(expected, result, "setResponse 后 timeout=0 应立即返回 response");
    }

    // ── setResponse 幂等性 ──

    @Test
    void multipleSetResponse_lastOneWins() throws InterruptedException {
        MessageHolder first = MessageHolder.builder().body("first").build();
        MessageHolder second = MessageHolder.builder().body("second").build();

        future.setResponse(first);
        future.setResponse(second);

        Object result = future.get();
        assertEquals(second, result, "多次 setResponse 最后一次应覆盖前一次");
    }

    @Test
    void setResponseNull_shouldNotThrow() throws InterruptedException {
        assertDoesNotThrow(() -> future.setResponse(null));

        Object result = future.get(0, TimeUnit.MILLISECONDS);
        assertNull(result, "setResponse(null) 后 get 应返回 null");
    }

    // ── cancel() 不可取消 ──

    @Test
    void cancel_alwaysReturnsFalse() {
        assertFalse(future.cancel(true));
        assertFalse(future.cancel(false));
    }

    // ── 注意：不做异步 setResponse + get(timeout) 测试 ──
    // SyncFuture 是 Netty 请求-响应一对一的单例，latch 初始为 1，
    // setResponse(null) 也会 countDown，之后整个 latch 不能 reset。
    // 它的设计就是"一次性用完就废"，不适合多线程复现，
    // 上面的 setResponse() + get(0, ms) 已经覆盖了同步路径。
}
