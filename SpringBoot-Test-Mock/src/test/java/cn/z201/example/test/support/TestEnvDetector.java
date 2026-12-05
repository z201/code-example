package cn.z201.example.test.support;

/**
 * 测试环境检测器：根据 Maven profile 决定中间件 host 来源。
 *
 * MVP 策略：
 * - dev profile: 使用 SwitchHosts 域名映射（本地开发）
 * - test profile: 使用 127.0.0.1（远程容器化测试）
 *
 * 域名映射由 SwitchHosts 应用管理，当前版本：
 *   mysql.z201.cn     → 192.168.31.161
 *   redis.z201.cn     → 192.168.31.161
 *   zookeeper.z201.cn → 192.168.31.161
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
     * 基于当前 profile 返回中间件 host。
     *
     * @param middleware 中间件类型
     * @return dev profile → SwitchHosts 域名；其他 → 127.0.0.1
     */
    public static String resolveHost(Middleware middleware) {
        if ("dev".equals(activeProfile())) {
            switch (middleware) {
                case MySQL:       return HOST_DEV_MYSQL;
                case REDIS:       return HOST_DEV_REDIS;
                case ZOOKEEPER:   return HOST_DEV_ZOOKEEPER;
                case ROCKETMQ:    return HOST_DEV_ROCKETMQ;
                case NACOS:       return HOST_DEV_NACOS;
                default:          return middleware.getDefaultHost();
            }
        }
        return HOST_TEST;
    }
}
