package cn.z201.example.test.support;

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeAll;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Collections;
import java.util.Set;

/**
 * 集成测试门禁健康检查基类。
 *
 * 工作机制：
 *   子类在构造函数中声明依赖的中间件类型集合，
 *   @BeforeAll 阶段逐个检测 TCP 端口可达性，
 *   任何一个不可达则 Assumptions.assumeFalse → 测试优雅 SKIP。
 *
 * 为什么用 Socket 而不是 Spring Test @ConditionalOnProperty？
 *   因为门禁发生在 Spring ApplicationContext 启动前——
 *   我们不想为了"中间件挂了"去启动 Spring Context 然后崩掉。
 *
 * 用法：
 * <pre>{@code
 * class SpringBootRedisBloomIntegrationTCase extends AbstractMiddlewareHealthCheck {
 *     SpringBootRedisBloomIntegrationTCase() {
 *         super(Collections.singleton(Middleware.REDIS));
 *     }
 *     // @Test methods ...
 * }
 * }</pre>
 */
public abstract class AbstractMiddlewareHealthCheck {

    /** TCP 连接超时（毫秒） */
    private static final int SOCKET_TIMEOUT_MS = 3000;

    private final Set<Middleware> required;

    protected AbstractMiddlewareHealthCheck(Set<Middleware> required) {
        this.required = required == null ? Collections.<Middleware>emptySet() : required;
    }

    @BeforeAll
    static void globalPreCheck() {
        // 占位符：子类的 @BeforeAll 会调用 checkMiddlewareAvailability()
    }

    /**
     * 子类在自己的 @BeforeAll 中调用此方法。
     * 检测声明的所有中间件端口，任一不可达则 assumeFalse → SKIP。
     */
    protected void checkMiddlewareAvailability() {
        for (Middleware middleware : required) {
            String host = TestEnvDetector.resolveHost(middleware);
            int port = middleware.getDefaultPort();

            if (!isPortOpen(host, port)) {
                Assumptions.assumeFalse(true, String.format(
                        "⚠️  门禁跳过测试: %s 不可达 (%s:%d, profile=%s)",
                        middleware.getDisplayName(), host, port, TestEnvDetector.activeProfile()));
                return;
            }
        }
    }

    /**
     * 检测 TCP 端口是否可达。
     * JDK 8 兼容写法。
     */
    static boolean isPortOpen(String host, int port) {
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
