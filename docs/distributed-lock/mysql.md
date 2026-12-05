# MySQL 分布式锁

> 模块：`SpringBoot-Distributed-Lock-Mysql` · 中间件：MySQL 8.0 · 调研日期：2026-12-06

---

## 1. 命题定义

### 1.1 一句话命题

如何用 MySQL 表 + `INSERT ... SELECT` + `SELECT ... FOR UPDATE` 实现分布式互斥锁。

### 1.2 背景与动机

分布式互斥锁是并发控制的基础组件。在已有 MySQL 的业务场景下，用现有数据库做锁实现可以避免引入新中间件（如 Redis/ZK）带来的运维复杂度。适合锁粒度粗、冲突概率低、对性能要求不极致的场景。

### 1.3 成功 / 失败标准

| 指标 | 目标 | 度量方式 |
|------|------|----------|
| 锁获取正确 | 多线程互斥、无死锁 | IntegrationTCase `1/1` 通过 |
| 锁释放正确 | 进程挂掉后锁最终释放 | 手动 kill + 等待 TTL |
| 门禁通过 | MySQL 可达 + 库存在 | `@BeforeAll gate()` |

---

## 2. 候选方案对比

### 2.1 候选方案

| 方案 | 核心机制 | 本模块选了吗 |
|------|----------|-------------|
| A. 唯一索引 + `INSERT ... ON DUPLICATE KEY UPDATE` | 唯一索引冲突 = 抢锁失败 | ✅ |
| B. `SELECT ... FOR UPDATE` 悲观锁 | 行锁阻塞 = 持锁 | 部分使用（unLock 辅助） |
| C. `GET_LOCK()` 命名锁 | MySQL 内置函数 | ❌ 进程挂掉不自动释放 |
| D. Redisson/RLock | MySQL 不用 | ❌ |

### 2.2 决策日志

| # | 决策 | Why | 放弃的方案 |
|---|------|-----|-----------|
| D1 | 建表 + 唯一索引 | 最直观，INSERT 冲突天然互斥 | GET_LOCK（跨进程不释放） |
| D2 | 锁行保存 `expire_time` 字段 | 进程挂掉后 TTL 过期让锁可重抢 | FOR UPDATE 锁（连接断了锁才释放，MySQL 连接池场景下不灵活） |
| D3 | `DistributedLockTool` 作为静态工具类 | 无状态，不依赖 Spring Context | 做 Bean + AOP 切面（学习场景过重） |

---

## 3. 架构设计

### 3.1 组件结构

| 组件 | 类型 | 职责 |
|------|------|------|
| `DistributedLockTool` | 工具类（static） | `lock(key, expireMs, clientId)` / `unLock(key, clientId)` 核心实现 |
| `AppApplicationController` | Controller | HTTP 接口演示：`/lock` `/unlock` |
| `AppApplication` | Main | SpringBoot 启动入口 |

### 3.2 Maven 依赖

| 依赖 | scope | 用途 |
|------|-------|------|
| `spring-boot-starter-jdbc` | compile | JDBC 连接 |
| `mysql-connector-j` | compile | MySQL Driver |
| `HikariCP` | compile | 连接池 |
| `junit-jupiter-api` | test | 测试框架 |

### 3.3 中间件拓扑

```
单实例 MySQL 8.0.23

端口: 临时栈 3307 / 准生产 3306
数据库: distributed_lock_mysql
核心表: distributed_lock（唯一索引 key，expire_time, client_id）
```

---

## 4. 实验设计

### 4.1 集成测试设计

| IntegrationTCase | 验证链路 | 中间件 |
|------------------|----------|--------|
| `SpringBootDistributedLockMysqlIntegrationTCase` | HTTP Controller → `DistributedLockTool` → MySQL | MySQL 8 |

门禁：`@BeforeAll` Socket 检测 MySQL 3307 可达 + 数据库存在，不可达则 `Assumptions.assumeFalse` 跳过。

### 4.2 run-integration.sh SOP

```bash
cd test-env/scripts
./run-integration.sh --module SpringBoot-Distributed-Lock-Mysql
```

所需 profile：`mysql`

---

## 5. 实验结果

### 5.1 通过情况

| 指标 | 结果 |
|------|------|
| IntegrationTCase 通过 | 1 / 1 ✅（Phase 3 远程真跑） |
| 中间件健康检查 | MySQL Socket + 库 `distributed_lock_mysql` 就绪 |

### 5.2 发现的边界条件

| 问题 | 根因 | 修法 |
|------|------|------|
| MySQL 8 `batch_readline` 导致 init SQL 崩溃 | bind mount .sql 文件兼容性 bug | `docker exec -i mysql < init.sql` 手动执行 |
| H2 Driver 抢占 MySQL URL | classpath 残留 H2 test scope | 删除 H2 依赖 + 强制 driver-class-name |

---

## 6. 结论

### 6.1 可行性判定

⚠️ **有条件通过**。适合 MySQL 已存在、锁粒度不高的场景；不推荐作为高并发场景的唯一方案。

### 6.2 生产落地建议

- **锁续期机制必须自己实现**：单纯靠 `expire_time` 过期释放，长事务可能在未完成时被抢走
- **连接池配置重要**：HikariCP `maxLifetime` 应小于 MySQL `wait_timeout`，否则 stale connection 会导致锁"幽灵持有"
- **禁止用 `GET_LOCK()`**：连接断开才释放，进程 crash 后连接池不会立即回收
- **唯一索引是核心**：抢锁用 `INSERT` 而不是 `UPDATE`，唯一索引冲突 = 原子互斥

### 6.3 与同场景方案的 Trade-off

| 维度 | 本方案 (MySQL) | Redis SETNX | ZK Curator |
|------|---------------|-------------|------------|
| 引入新中间件 | ❌ 没有 | ✅ 需要 | ✅ 需要 |
| 数据持久化 | ✅ ACID 保证 | ⚠️ RDB/AOF 可能丢 | ✅ ZAB 强一致 |
| 锁续期 | ❌ 需自己实现 | ✅ Redisson watchdog | ✅ Curator 自动 |
| 公平性 | ❌ 无天然保证 | ❌ 无天然保证 | ✅ FIFO |
| 额外表 | ✅ 需建 `distributed_lock` | ❌ 无 | ❌ 无 |
| 并发上限 | 低（受 MySQL 连接池约束） | 高（Redis 单线程吞吐） | 中（ZK 节点操作） |

---

## 7. 参考资料

- [Redisson vs MySQL 分布式锁对比](https://github.com/redisson/redisson/wiki/8.-distributed-locks-and-synchronizers)
- [Martin Kleppmann: How to do distributed locking](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) — MySQL 锁的经典批判

---

> ⚠️ Kleppmann 2016 年的文章已经证明：**在异步网络下任何分布式锁都可能失效**（Fencing Token 机制）。本表的对比都是在"同步网络假设"下的工程实用主义，不是理论安全。
