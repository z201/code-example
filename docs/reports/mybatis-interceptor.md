# MyBatisInterceptor 扩展点技术组件调研报告

> **文档类型**：场景报告 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Mybatis-Explain · SpringBoot-Mybatis-Snowflake · SpringBoot-Mybatis-Audit（拦截器部分）
> **SOP 配套**：`test-env/scripts/run-integration.sh --module <模块名>`
> **可复现性**：✅

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| Interceptor | MyBatis `org.apache.ibatis.plugin.Interceptor` | MyBatis 四大核心对象的拦截机制 |
| Executor | MyBatis 执行器 | MyBatis 内部执行层 |
| StatementHandler | MyBatis 语句处理器 | SQL 预编译 + 设置参数 + 执行 |
| ParameterHandler | MyBatis 参数处理器 | 设置 SQL 预编译参数 |
| ResultSetHandler | MyBatis 结果集处理器 | 处理查询结果 |
| @Intercepts | MyBatis 拦截器注解 | 声明拦截哪些目标对象的哪些方法 |
| @Signature | MyBatis 拦截器注解 | 声明拦截具体的方法签名 |

---

## 二、执行摘要

### 2.1 一句话结论

三个模块都实现了 `org.apache.ibatis.plugin.Interceptor` 接口，但**拦截目标不同、拦截时机不同、拦截后做的事完全不同**——这正好说明 MyBatis Interceptor 扩展点的灵活性：在 SQL 生命周期的任何时刻插入自定义逻辑。

### 2.2 关键洞察

1. **Audit 和 Snowflake 都拦截 `Executor.update`**，但 Audit 给 INSERT/UPDATE 自动填充"创建人/更新时间"，Snowflake 给 INSERT 自动填充雪花 ID
2. **Explain 拦截的是查询的 SQL 字符串**，在执行前 `EXPLAIN` 一次看执行计划
3. **三个模块的 MybatisConfig 注册方式不同**：Audit/Snowflake 用 MyBatis Plus 配置；Explain 有独立 `ExplainResultDto` 收集执行计划结果

---

## 三、候选方案横向对比

### 3.1 对比总表

| 维度 | Audit（拦截器部分） | Explain | Snowflake |
|------|---------------------|---------|-----------|
| 拦截目标 | `Executor.update` | 查询（具体目标待确认） | `Executor.update` |
| 拦截时机 | SQL 执行前 | SQL 执行前（加 EXPLAIN） | SQL 执行前 |
| 拦截后做什么 | INSERT/UPDATE 自动填充主键、创建人、更新时间 | 给 SELECT SQL 前面加 `EXPLAIN` 执行，收集执行计划结果 | INSERT 自动生成雪花 ID |
| 注解 | `@Intercepts @Signature` | `@Intercepts @Signature` | `@Intercepts @Signature` |
| 辅助工具 | `BaseEntity`（字段定义） | `ExplainResultDto`（结果收集） | `SnowflakeTool`（ID 生成器） |
| 核心业务类 | `AuditRepository` + `AuditService` | `AccountDao` + `Account` | `AccountDao` + `Account` + `SnowflakeTool` |

### 3.2 Mybatis-Audit 拦截器（SpringBoot-Mybatis-Audit）

**拦截目标**：`Executor.update`

**核心逻辑**：拦截 INSERT/UPDATE，给实体对象的 `createId`/`updateId`/`createTime`/`updateTime`/`enable` 字段自动填充。这些字段在 `BaseEntity` 里定义。

**注册方式**：MybatisConfig（配置类）里配置 MyBatis Plus。

### 3.3 Mybatis-Explain（SpringBoot-Mybatis-Explain）

**拦截目标**：SELECT 查询 SQL 执行前

**核心逻辑**：获取 MappedStatement 的 SQL 字符串 → 在前面拼 `EXPLAIN` → 执行 EXPLAIN → 结果收集到 `ExplainResultDto` → 原查询正常执行。

**核心类**：`Account`（实体）· `AccountDao`（Mapper）· `ExplainResultDto`（EXPLAIN 结果）· `TestTool`（生成测试数据）· `MybatisInterceptor`（拦截器）· `MybatisConfig`。

**Maven 依赖**：`mybatis-plus-boot-starter` · `jfairy`（假数据生成）· `jpinyin`（拼音转换）

### 3.4 Mybatis-Snowflake（SpringBoot-Mybatis-Snowflake）

**拦截目标**：`Executor.update`（同 Audit）

**核心逻辑**：拦截 INSERT → 检查主键字段是否为空 → 为空则用 `SnowflakeTool.nextId()` 生成雪花 ID → 填充到实体对象的主键字段。

**核心类**：`SnowflakeTool`（雪花算法实现）· `AccountToolService`（业务层）· `BaseEntity`（含 `id` 字段）· `MybatisInterceptor`（拦截器）· `MybatisConfig`。

**Maven 依赖**：`mybatis-plus-boot-starter` · `jfairy` · `jpinyin`

---

## 四、JDBC 层扩展方案对比（Batch + DynamicDS）

两个模块走的是**完全不同的扩展点**——不是 Interceptor，而是更底层的 JDBC 配置层。

### 4.1 Mybatis-Batch（SpringBoot-Mybatis-Batch）

**扩展机制**：`ExecutorType.BATCH`

**核心原理**：用 `sqlSessionFactory.openSession(ExecutorType.BATCH, false)` 打开批量会话 → 循环调用 mapper 的 `batchInsert(list)` → 调 `sqlSession.flushStatements()` 一次性提交。

**与 Interceptor 的区别**：这不是拦截器——是用 MyBatis 提供的批量执行器替换默认执行器。

**核心类**：`BatchDao`（批量操作封装）· `TableDataDao`（Mapper，含 `<insert id="batchInsert">` + `<foreach>`）· `TableData`（实体）。

**Maven 依赖**：`mybatis-plus-boot-starter` · `lombok` · `jmh-core`（含 JMH benchmark）

### 4.2 Dynamic-Data-Source（SpringBoot-Dynamic-Data-Source）

**扩展机制**：`AbstractRoutingDataSource` 抽象路由数据源（Spring JDBC 层扩展）

**核心原理**：`DynamicRoutingDataSource extends AbstractRoutingDataSource` → 重写 `determineCurrentLookupKey()` → 返回 `DynamicDataSourceContextHolder.getContextKey()`（ThreadLocal 存的）。AOP 切面拦截 Service 方法 → 根据方法注解 `@DataSource("master")` 往 ThreadLocal 写 key → MyBatis 执行时拿到正确的数据源。

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `DynamicRoutingDataSource` | Config | `extends AbstractRoutingDataSource`，重写 `determineCurrentLookupKey()` |
| `DynamicDataSourceContextHolder` | Context | ThreadLocal 存储当前数据源 key |
| `DynamicRoutingDataSourceConfig` | Config | 创建主/从 DataSource Bean → 注册到 RoutingDataSource |
| `DynamicJdbcTemplateManager` | Manager | JDBC 模板封装 |
| `TenantInfo` + `TenantInfoDao` | 实体 | 租户表（多租户场景示范） |

**关键发现**：`DynamicRoutingDataSourceConfig` 有 `@PostConstruct`（原计划初始化 DataSource），但实测在启动时会触发 `BeanCurrentlyInCreation` 循环依赖。**修复方案**：改用 `@EventListener(ApplicationReadyEvent.class)` 监听应用就绪事件再执行初始化。

---

## 五、生产边界条件分析

### 5.1 Interceptor 的边界

| 问题 | 影响 | 修法 |
|------|------|------|
| 拦截器顺序不确定 | 多个拦截器对同一条 SQL 都做修改时顺序决定最终结果 | 用 `@Order` 指定顺序 |
| 不要改查询 SQL 的返回值 | Explain 拦截器如果修改了 ResultSet 会破坏业务数据 | Explain 是单独跑的，不影响原查询 |
| Batch flushStatements 失败 | 批量执行时中间有失败，前面的语句可能已经执行 | 事务管理要加 Spring `@Transactional` |

### 5.2 DynamicDataSource 的边界

| 问题 | 影响 | 修法 |
|------|------|------|
| ThreadLocal 清理不彻底 | Web 请求结束后 ThreadLocal 还残留上一次的 key → 串数据源 | 在 Filter 的 finally 里 `remove()` ThreadLocal |
| 事务内不能切数据源 | Spring 事务在连接创建时就锁定了 DataSource | 切数据源要在事务外（或用 TransactionalPropagation.NOT_SUPPORTED） |
| 多租户场景 key 管理 | 每个请求都要 setDataSourceKey | AOP 切面 + @DataSource 注解自动注入 |

### 5.3 踩坑速查

| 问题 | 根因 | 修法 |
|------|------|------|
| DynamicDataSource @PostConstruct 循环依赖 | Bean 创建时依赖 DataSource，但 DataSource 本身还没就绪 | 改用 `@EventListener(ApplicationReadyEvent.class)` |
| DynamicDataSource 需排除 DataSourceAutoConfiguration | Spring Boot 自动配置的 HikariCP 会生成空 jdbcUrl 的连接池 | `@SpringBootApplication(exclude = DataSourceAutoConfiguration.class)` |
| DynamicDataSource 条件注入死锁 | @ConditionalOnBean 会触发 Bean 提前创建 | 去掉条件注解，改用 `applicationContext.getBean()` |

---

## 六、选型矩阵

### 6.1 按业务场景推荐

| 场景 | 扩展机制 | 对应模块 |
|------|----------|----------|
| SQL 执行计划分析 | MyBatisInterceptor → SELECT 前 EXPLAIN | Explain |
| 主键自动生成 | MyBatisInterceptor → INSERT 前设置主键 | Snowflake |
| 审计字段自动填充 | MyBatisInterceptor → INSERT/UPDATE 前填充 | Audit |
| 批量插入/更新 | `ExecutorType.BATCH` 执行器 | Batch |
| 多数据源路由 | Spring `AbstractRoutingDataSource` | Dynamic-Data-Source |

### 6.2 Trade-off：Interceptor vs RoutingDataSource

| 维度 | MyBatisInterceptor | AbstractRoutingDataSource |
|------|--------------------|--------------------------|
| 扩展层 | MyBatis 内部（SQL 生成前后） | Spring JDBC（DataSoure 路由层） |
| 作用范围 | MyBatis Mapper 的 SQL | 所有 JDBC 操作（包括 JdbcTemplate） |
| 典型用途 | 修改 SQL / 填充字段 / 执行 EXPLAIN | 多数据源切换（主从/多租户） |
| 复杂度 | 中 | 中高 |

---

## 七、参考资料

- [MyBatis 官方: Plugin 机制](https://mybatis.org/mybatis-3/plugin.html)
- [Spring: AbstractRoutingDataSource](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/jdbc/datasource/lookup/AbstractRoutingDataSource.html)
- [MyBatis Plus: MetaObjectHandler](https://baomidou.com/pages/4c6bcf/) — 更成熟的自动填充方案

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿（合并了 MyBatisInterceptor 3 模块 + JDBC 扩展 2 模块） |
