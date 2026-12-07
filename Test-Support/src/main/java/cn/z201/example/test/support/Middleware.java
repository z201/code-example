package cn.z201.example.test.support;

import java.util.Arrays;
import java.util.List;

/**
 * 被测模块依赖的中间件类型声明。
 * 用于门禁健康检查的依赖清单。
 *
 * 每个枚举值携带：
 *   - propertyKeys: 命令行 -D 参数名列表（按优先级排序）
 *   - envVars:      环境变量名列表（按优先级排序）
 *   - defaultPort:  默认端口（-D/db.host 不带端口时用）
 *   - fallbackHost: 兜底 host（-D 和 env 都没给时用）
 *
 * 三级回退协议：propertyKey → envVar → fallbackHost
 * 兼容 run-integration.sh 传的 -Ddb.host + -Dredis.host + -Dzookeeper.host
 * 也兼容 Spring Boot 原生 -Dspring.redis.host / -Dspring.datasource.url 场景
 *
 * @see AbstractMiddlewareHealthCheck
 * @see TestEnvDetector
 */
public enum Middleware {

    /**
     * MySQL（也用于 PostgreSQL 门禁：run-integration.sh 传 -Ddb.host 同时驱动 MySQL 和 PG 分支）
     * propertyKeys 优先 db.host（语义中立）、fallback mysql.host（向后兼容）
     */
    MYSQL("MySQL/PostgreSQL", "db.host", "mysql.host") {
        @Override
        public int getDefaultPort() {
            // db.port 语义中立，mysql.port/mysql.port 为 fallback
            return TestEnvDetector.resolvePort(this);
        }

        @Override
        public int getStaticDefaultPort() {
            return 3306;
        }
    },

    /**
     * Redis（兼容 redis.host 和 spring.redis.host 两种用法）
     */
    REDIS("Redis", "redis.host", "spring.redis.host") {
        @Override
        public int getDefaultPort() {
            return TestEnvDetector.resolvePort(this);
        }

        @Override
        public int getStaticDefaultPort() {
            return 6379;
        }
    },

    /**
     * Zookeeper
     */
    ZOOKEEPER("Zookeeper", "zookeeper.host") {
        @Override
        public int getDefaultPort() {
            return TestEnvDetector.resolvePort(this);
        }

        @Override
        public int getStaticDefaultPort() {
            return 2181;
        }
    },

    ROCKETMQ("RocketMQ NameServer") {
        @Override
        public int getDefaultPort() {
            return 9876;
        }

        @Override
        public int getStaticDefaultPort() {
            return 9876;
        }
    },

    NACOS("Nacos") {
        @Override
        public int getDefaultPort() {
            return 8848;
        }

        @Override
        public int getStaticDefaultPort() {
            return 8848;
        }
    };

    // ── 字段 ──

    private final String displayName;
    /** 按优先级排序的 -D 属性名列表 */
    private final List<String> propertyKeys;
    /** 按优先级排序的环境变量名列表 */
    private final List<String> envVars;

    // ── 构造函数 ──

    /** 完整构造：指定多个 -D 属性名和 env 变量名 */
    Middleware(String displayName, String... propertyKeys) {
        this.displayName = displayName;
        this.propertyKeys = Arrays.asList(propertyKeys);
        // 默认 env 变量名由 propertyKey 推导（大写 + 点转下划线）
        this.envVars = deriveEnvVars(propertyKeys);
    }

    /** 自定义 env 变量名构造 */
    Middleware(String displayName, String[] propertyKeys, String[] envVars) {
        this.displayName = displayName;
        this.propertyKeys = Arrays.asList(propertyKeys);
        this.envVars = Arrays.asList(envVars);
    }

    // ── 方法 ──

    /** 从 propertyKeys 推导 env 变量名：db.host → DB_HOST，redis.host → REDIS_HOST */
    private static List<String> deriveEnvVars(String... propertyKeys) {
        String[] result = new String[propertyKeys.length];
        for (int i = 0; i < propertyKeys.length; i++) {
            result[i] = propertyKeys[i].toUpperCase().replace('.', '_');
        }
        return Arrays.asList(result);
    }

    public String getDisplayName() {
        return displayName;
    }

    public List<String> getPropertyKeys() {
        return propertyKeys;
    }

    public List<String> getEnvVars() {
        return envVars;
    }

    /**
     * 解析实际 host，三级回退：propertyKey → envVar → "127.0.0.1"
     * 这是 MiddlewareTCase 手写 gate() 的核心逻辑，统一收敛到此处
     */
    public String resolveHost() {
        // 1. -D 属性名（优先级最高）
        for (String key : propertyKeys) {
            String value = System.getProperty(key);
            if (value != null && !value.isEmpty()) {
                return value;
            }
        }
        // 2. 环境变量
        for (String env : envVars) {
            String value = System.getenv(env);
            if (value != null && !value.isEmpty()) {
                return value;
            }
        }
        // 3. profile 级 host（dev → SwitchHosts 域名；test → 127.0.0.1）
        return TestEnvDetector.resolveHost(this);
    }

    /**
     * 解析实际 port，三级回退：propertyKey.replace(".host", ".port") → envVar.replace("_HOST", "_PORT") → 默认端口
     */
    public abstract int getDefaultPort();

    /** 枚举值声明时的静态默认端口（不做解析） */
    public abstract int getStaticDefaultPort();
}
