package cn.z201.example.test.support;

/**
 * 测试环境检测器：统一 host/port 三级回退解析。
 *
 * 三级回退协议（MiddlewareTCase 手写 gate() 的核心逻辑收敛到此处）：
 *   -D 属性名（最高优先级，run-integration.sh 注入）
 *     → 环境变量（次级，本地手动设）
 *       → profile 默认值（dev → SwitchHosts 域名；test → 127.0.0.1）
 *
 * 设计原则：
 *   - 语义中立的 db.host/db.port 同时驱动 MySQL 和 PostgreSQL
 *   - redis.host 优先，spring.redis.host 作为 fallback
 *   - dev profile 用 SwitchHosts 域名（192.168.31.161 准生产）
 *   - test profile 用 127.0.0.1（远程临时容器栈）
 */
public final class TestEnvDetector {

    /** Maven profile 系统属性名 */
    public static final String PROFILE_PROPERTY = "spring.profiles.active";

    /** dev profile 下使用 SwitchHosts 域名 */
    public static final String HOST_DEV_MYSQL = "mysql.z201.cn";
    public static final String HOST_DEV_REDIS = "redis.z201.cn";
    public static final String HOST_DEV_ZOOKEEPER = "zookeeper.z201.cn";
    public static final String HOST_DEV_ROCKETMQ = "rocketmq.z201.cn";
    public static final String HOST_DEV_NACOS = "nacos.z201.cn";

    /** test profile 下使用本地容器 */
    public static final String HOST_TEST = "127.0.0.1";

    private TestEnvDetector() {
        // utility class
    }

    /**
     * 获取当前激活的 Spring profile。
     * 默认 test profile（门禁检查应该在 test/integration-test 下生效）。
     */
    public static String activeProfile() {
        return System.getProperty(PROFILE_PROPERTY, "test");
    }

    /**
     * 基于当前 profile 返回中间件 host（仅用于三级回退的"第三级"兜底）。
     * 前两级（-D 属性 + env）已由 Middleware.resolveHost() 处理。
     */
    public static String resolveHost(Middleware middleware) {
        if ("dev".equals(activeProfile())) {
            switch (middleware) {
                case MYSQL:        return HOST_DEV_MYSQL;
                case REDIS:        return HOST_DEV_REDIS;
                case ZOOKEEPER:    return HOST_DEV_ZOOKEEPER;
                case ROCKETMQ:     return HOST_DEV_ROCKETMQ;
                case NACOS:        return HOST_DEV_NACOS;
                default:           return HOST_TEST;
            }
        }
        return HOST_TEST;
    }

    /**
     * 解析 port（三级回退）。
     * propertyKeys 里的每个 key 把 ".host" 换成 ".port" 查找。
     * 例：Middleware.MYSQL propertyKeys = ["db.host", "mysql.host"]
     *     → 先查 -Ddb.port，再查 -Dmysql.port
     */
    static int resolvePort(Middleware middleware) {
        // 1. -D 属性（把 propertyKeys 里的 ".host" 换成 ".port"）
        for (String key : middleware.getPropertyKeys()) {
            String portKey = key.replace(".host", ".port");
            String value = System.getProperty(portKey);
            if (value != null && !value.isEmpty()) {
                try {
                    return Integer.parseInt(value);
                } catch (NumberFormatException ignored) {
                    // 继续 fallback
                }
            }
        }
        // 2. 环境变量（envVars 里的每个变量把 "_HOST" 换成 "_PORT"）
        for (String env : middleware.getEnvVars()) {
            String portEnv = env.replace("_HOST", "_PORT");
            String value = System.getenv(portEnv);
            if (value != null && !value.isEmpty()) {
                try {
                    return Integer.parseInt(value);
                } catch (NumberFormatException ignored) {
                    // 继续 fallback
                }
            }
        }
        // 3. 默认端口（硬编码）
        return middleware.getStaticDefaultPort();
    }
}
