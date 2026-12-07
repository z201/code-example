package cn.z201.example.test.support;

import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * L3 MiddlewareTCase 统一基类。
 *
 * 只统一一件事：@ExtendWith(SpringExtension.class)。
 *
 * 为什么基类不写 @SpringBootTest？
 *   Spring @SpringBootTest 注解属性不继承——子类一旦自己写 @SpringBootTest(classes=...)，
 *   基类的 webEnvironment=NONE 会被覆盖丢失。所以每个子类必须自己声明完整的 @SpringBootTest。
 *
 * 为什么基类不写 @Transactional？
 *   只有 MySQL/PG 模块有 DataSource 才能事务回滚，Redis/ZK 模块没有会崩。
 *   需要事务的子类自己加 @Transactional。
 *
 * 用法：
 * <pre>{@code
 * // MySQL 模块（有 DataSource → 可以 @Transactional）
 * @Transactional
 * @SpringBootTest(classes = AppApplication.class, webEnvironment = WebEnvironment.NONE)
 * class SpringBootMybatisAuditMiddlewareTCase extends BaseMiddlewareTCase {
 *     // 子类自己声明 JdbcTemplate、@BeforeAll 门禁、@BeforeEach Data Factory 清理
 * }
 *
 * // Redis 模块（无 DataSource → 不能 @Transactional）
 * @SpringBootTest(classes = AppApplication.class, webEnvironment = WebEnvironment.NONE)
 * class SpringBootRedisBloomMiddlewareTCase extends BaseMiddlewareTCase { ... }
 * }</pre>
 */
@ExtendWith(SpringExtension.class)
public abstract class BaseMiddlewareTCase {
    // 仅统一 SpringExtension，其他全部由子类按需声明
}
