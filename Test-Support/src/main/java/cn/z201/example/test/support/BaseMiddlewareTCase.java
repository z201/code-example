package cn.z201.example.test.support;

import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * L3 MiddlewareTCase 统一基类。
 *
 * 统一两件事：
 *   1. {@code @ExtendWith(SpringExtension.class)} —— Spring 容器上下文
 *   2. 继承 {@link AbstractMiddlewareHealthCheck} —— 子类 gate() 直接用 verify()
 *
 * 为什么基类不写 @SpringBootTest？
 *   Spring @SpringBootTest 注解属性不继承——子类一旦自己写 @SpringBootTest(classes=...)，
 *   基类的 webEnvironment=NONE 会被覆盖丢失。所以每个子类必须自己声明完整的 @SpringBootTest。
 *
 * 为什么基类不写 @Transactional？
 *   只有 MySQL/PG 模块有 DataSource 才能事务回滚，Redis/ZK 模块没有会崩。
 *   需要事务的子类自己加 @Transactional。
 *
 * 子类 gate() 写法（全部 20 个 MiddlewareTCase 统一收敛到这一行）：
 * <pre>{@code
 * @BeforeAll
 * static void gate() { verify(Middleware.MYSQL); }            // 单 MySQL 模块
 * @BeforeAll
 * static void gate() { verify(Middleware.REDIS); }            // 单 Redis 模块
 * @BeforeAll
 * static void gate() { verify(Middleware.MYSQL, Middleware.REDIS); }  // MySQL + Redis
 * }</pre>
 *
 * verify() 内部自动处理：
 *   - -Ddb.host / -Dredis.host 命令行参数（run-integration.sh 注入）
 *   - MYSQL_HOST / REDIS_HOST 环境变量（手动本地跑）
 *   - profile 默认值（dev → SwitchHosts；test → 127.0.0.1）
 *   - TCP 端口检测 + Assumptions.assumeFalse 优雅 SKIP
 */
@ExtendWith(SpringExtension.class)
public abstract class BaseMiddlewareTCase extends AbstractMiddlewareHealthCheck {
    // 统一 SpringExtension + 继承 HealthCheck verify() 工具
}
