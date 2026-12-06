# Mock 测试 + MySQL/Redis 双存储联合场景 调研报告

> **文档类型**：场景报告 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Test-Mock · SpringBoot-Mysql-Redis
> **SOP 配套**：`./test-env/scripts/run-integration.sh --module <模块名>`
> **可复现性**：✅

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| @MockBean | Spring Boot Test 注解 | 替换 Spring Context 中某个 Bean 为 Mock |
| @InjectMocks | Mockito 注解 | 把 Mock 注入到被测类 |
| @Spy | Mockito 注解 | 部分 Mock，非 Mock 方法真实执行 |
| 双存储 | MySQL + Redis 联合 | 持久化 + 缓存分层 |

---

## 二、执行摘要

### 2.1 一句话结论

两个模块**没有直接关系**——Test-Mock 是测试支撑层（演示 Mockito + @MockBean 范例，同时集成 MySQL + Redis 双 Repository 场景），Mysql-Redis 是业务层（纯 MySQL + Redis 联合场景示范）。合并成一份报告是因为它们都涉及**双存储联合**和**Mock 测试**。

### 2.2 关键洞察

1. **Test-Mock 同时连接了 MySQL 和 Redis**——两个 Repository（`MysqlVersionRepository` + `RedisVersionRepository`）分别查版本号，验证双数据源配置
2. **AppController 有 `/{clazz}` 路径**——可能是动态调用不同 Repository 的演示
3. **Mysql-Redis 只有一个 RedisConfig**——业务逻辑在 Controller 层，比较简单

---

## 三、各模块核心机制

### 3.1 SpringBoot-Test-Mock

**核心类**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `AppController` | Controller | HTTP `/{clazz}` 接口 |
| `AppServiceI` / `AppServiceImpl` | Service | 业务层 |
| `MysqlVersionRepository` | Repository | MySQL 查询版本号 |
| `RedisVersionRepository` | Repository | Redis 查询版本号 |
| `RedisConfig` | Config | Lettuce 连接池 |

**Maven 依赖**（核心是同时引 MySQL + Redis）：

| 依赖 | scope | 用途 |
|------|-------|------|
| `spring-boot-starter-jdbc` | compile | JDBC |
| `mysql-connector-j` | compile | MySQL Driver |
| `spring-boot-starter-data-redis` | compile | Redis + Lettuce |
| `commons-pool2` | compile | 连接池 |
| `spring-boot-starter-webflux` | compile | Webflux |

**测试场景**：IntegrationTCase 里可能同时覆盖 Mock + 真实中间件两种模式。

### 3.2 SpringBoot-Mysql-Redis

**核心类**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `AppApplicationController` | Controller | 业务入口 |
| `RedisConfig` | Config | Lettuce 连接池 |

**Maven 依赖**：

| 依赖 | scope | 用途 |
|------|-------|------|
| `spring-boot-starter-jdbc` | compile | JDBC |
| `mysql-connector-j` | compile | MySQL |
| `spring-boot-starter-data-redis` | compile | Redis |
| `commons-pool2` | compile | 连接池 |

---

## 四、实验设计

### 4.1 可复现性检查清单

- [ ] Test-Mock：`./test-env/scripts/run-integration.sh --module SpringBoot-Test-Mock`（profile `mysql redis`）
- [ ] Mysql-Redis：`./test-env/scripts/run-integration.sh --module SpringBoot-Mysql-Redis`（profile `mysql redis`）

---

## 五、选型矩阵

| 场景 | 推荐方案 |
|------|----------|
| 业务分层（持久化 + 缓存） | Mysql + Redis 组合（本仓库两个模块都有示范） |
| Mock 测试范例 | Test-Mock 的 `@MockBean` / `@InjectMocks` |
| 同时连多个中间件 | Test-Mock 的双 Repository 模式 |

---

## 六、参考资料

- [Spring Boot Test: @MockBean](https://docs.spring.io/spring-boot/docs/current/reference/html/testing.html#testing.spring-boot.test.mock-bean)
- [Mockito 官方文档](https://javadoc.io/doc/org.mockito/mockito-core/latest/org/mockito/Mockito.html)

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿 |
