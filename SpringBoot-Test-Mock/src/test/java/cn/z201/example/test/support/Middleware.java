package cn.z201.example.test.support;

/**
 * 被测模块依赖的中间件类型声明。
 * 用于门禁健康检查的依赖清单。
 *
 * MVP 阶段: 直接枚举端口连接检查，后续可扩展为完整协议探测。
 *
 * @see AbstractMiddlewareHealthCheck
 */
public enum Middleware {

    MySQL("MySQL", "127.0.0.1", 3306),
    REDIS("Redis", "127.0.0.1", 6379),
    ZOOKEEPER("Zookeeper", "127.0.0.1", 2181),
    ROCKETMQ("RocketMQ NameServer", "127.0.0.1", 9876),
    NACOS("Nacos", "127.0.0.1", 8848);

    private final String displayName;
    private final String defaultHost;
    private final int defaultPort;

    Middleware(String displayName, String defaultHost, int defaultPort) {
        this.displayName = displayName;
        this.defaultHost = defaultHost;
        this.defaultPort = defaultPort;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDefaultHost() {
        return defaultHost;
    }

    public int getDefaultPort() {
        return defaultPort;
    }
}
