package cn.z201.example.test.support;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Assumptions;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * 集成测试门禁健康检查基类。
 *
 * 核心能力：
 *   1. {@link #verify(Middleware...)} — 子类 gate() 里调这个 static 方法，一行搞定门禁
 *   2. 自动三级回退解析 host/port（Middleware.resolveHost + TestEnvDetector.resolvePort）
 *   3. TCP 端口可达性检测 + Assumptions.assumeFalse 优雅 SKIP
 *
 * 设计意图：
 *   之前 20 个 MiddlewareTCase 手写 ~15 行重复的 Socket 代码，
 *   现在全部收敛到这个基类，子类 @BeforeAll gate() 只剩 1 行 verify()。
 *
 * 用法：
 * <pre>{@code
 * // 单中间件（MySQL）
 * @BeforeAll
 * static void gate() { verify(Middleware.MYSQL); }
 *
 * // 双中间件（MySQL + Redis）
 * @BeforeAll
 * static void gate() { verify(Middleware.MYSQL, Middleware.REDIS); }
 *
 * // 子类继承基类后直接用
 * public class SpringBootRedisBloomMiddlewareTCase extends BaseMiddlewareTCase {
 *     @BeforeAll
 *     static void gate() { verify(Middleware.REDIS); }
 * }
 * }</pre>
 *
 * 为什么 verify() 是 static？
 *   @BeforeAll 方法必须是 static 的——JUnit 5 在 Spring 容器启动前调用它，
 *   此时测试实例还没创建，所以不能调实例方法。
 */
@Slf4j
public abstract class AbstractMiddlewareHealthCheck {

    /** TCP 连接超时（毫秒） */
    private static final int SOCKET_TIMEOUT_MS = 3000;

    /** 抽象基类：构造函数留给子类调用，不允许外部直接实例化 */
    protected AbstractMiddlewareHealthCheck() {
    }

    // ── 核心工具方法 ──

    /**
     * 检查一组中间件的 TCP 端口可达性。
     * 任一不可达则 Assumptions.assumeFalse → 整个测试类优雅 SKIP。
     *
     * @param required 依赖的中间件类型（按实际依赖传，顺序无关）
     */
    protected static void verify(Middleware... required) {
        if (required == null || required.length == 0) {
            return;
        }
        for (Middleware mw : required) {
            String host = mw.resolveHost();
            int port = mw.getDefaultPort();
            log.info("🔒 门禁检测 {} 可达性: {}:{}", mw.getDisplayName(), host, port);
            if (!isPortOpen(host, port)) {
                log.warn("⚠️  门禁跳过: {} 不可达 ({}:{})", mw.getDisplayName(), host, port);
                Assumptions.assumeFalse(true, String.format(
                    "门禁跳过: %s 不可达 (%s:%d, profile=%s)",
                    mw.getDisplayName(), host, port, TestEnvDetector.activeProfile()));
                return;
            }
            log.info("✅ {} 可达，门禁通过", mw.getDisplayName());
        }
    }

    // ── 底层实现 ──

    /**
     * 检测 TCP 端口是否可达。
     * JDK 8 兼容写法（不用 try-with-resources 里 Socket 实现 AutoCloseable 的方式）。
     */
    private static boolean isPortOpen(String host, int port) {
        Socket socket = null;
        try {
            socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), SOCKET_TIMEOUT_MS);
            return true;
        } catch (IOException e) {
            return false;
        } finally {
            if (socket != null) {
                try {
                    socket.close();
                } catch (IOException ignored) {
                    // close failure is not a test failure
                }
            }
        }
    }
}
