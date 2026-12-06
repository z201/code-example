# 分布式锁技术组件调研报告

> **场景**：同一个命题（"如何实现分布式互斥锁"）的 4 种技术方案横向对比
> **模块**：Distributed-Lock-Mysql · Distributed-Lock-Redis · Distributed-Lock-Zookeeper · Distributed-Lock-Zookeeper-Curator
> **调研日期**：2026-12-06 · **SOP 配套**：`test-env/scripts/run-integration.sh --module <模块名>`

---

## 一、执行摘要

### 一句话结论

在本仓库验证的 4 种方案中，**Curator `InterProcessMutex` 是生产就绪度最高的选择**；**Redis SETNX + Lua** 在已有 Redis 基础设施的场景下性价比最好但需警惕主从切换丢锁；**MySQL 悲观锁** 适合零新组件预算的粗粒度场景；**ZK 原生临时顺序节点** 适合学习目的。

### 选型建议速查表

| 业务场景 | 推荐方案 | 理由 |
|----------|----------|------|
| 新系统，已有 ZK 集群 | Curator `InterProcessMutex` ✅ | 成熟、自动续期、重连安全、FIFO 公平 |
| 新系统，已有 Redis（无 ZK） | Redisson RLock 或手写 SETNX + Lua | 低延迟、秒级 TTL 足够可靠 |
| 已有 MySQL，零新组件预算 | MySQL 悲观锁 | 一张表搞定，运维成本最低 |
| 已有 ZK、需要 FIFO 公平性 | Curator（生产推荐）/ 原生临时顺序节点（学习） | 顺序节点天然 FIFO |

### 关键洞察（读完这节就够了）

1. **强一致 vs 低延迟不可兼得**：MySQL/ZK 提供强一致但吞吐受约束；Redis 性能高但主从切换有丢锁风险
2. **锁续期是核心门槛**：4 种方案中只有 Curator 和 Redisson 有内置自动续期机制
3. **FIFO 公平性只有 ZK 能天然提供**：顺序节点设计让每个客户端按请求顺序排队
4. **Kleppmann 2016 年的 RedLock 批判**仍然有效：异步网络下任何分布式锁都有理论安全边界

---

## 二、背景与动机

### 为什么调研分布式锁

分布式互斥锁是并发控制的基础组件。在单体应用中用 `synchronized` 或 `ReentrantLock` 就能解决的互斥问题，在多实例部署后变成了分布式问题。本仓库在 MySQL、Redis、Zookeeper 三种常见中间件上各实现了一种锁方案，覆盖了从简单到复杂、从弱一致到强一致的完整光谱。

### 成功 / 失败标准

| 指标 | 目标 | 度量方式 |
|------|------|----------|
| 互斥性 | 多客户端抢锁只有一个成功 | IntegrationTCase 多线程并发 |
| 自动释放 | 进程挂掉后锁最终释放 | TTL / 临时节点 session 过期 |
| 阻塞等待 | 支持非阻塞和阻塞两种语义 | `tryLock(timeout)` / `lock()` |
| 安全释放 | 只能释放自己持有的锁 | Lua 脚本 / session 隔离 |
| 公平性 | FIFO 顺序（可选） | 顺序节点天然保证 |

---

## 三、候选方案横向对比

### 3.1 对比总表

| 维度 | MySQL 悲观锁 | Redis SETNX + Lua | ZK 原生临时顺序节点 | ZK Curator InterProcessMutex |
|------|-------------|-------------------|-------------------|------------------------------|
| **核心机制** | 建表 + `INSERT ... SELECT` 抢锁行 | `SET NX PX` 原子抢锁 + Lua 原子解锁 | 临时顺序节点 → 前驱监听 + park/unpark | Curator 封装的标准锁实现 |
| **原子性保证** | MySQL 事务隔离级别 | Redis 单线程 + Lua | ZK ZAB 共识 | 同 ZK |
| **可靠性（主从丢锁）** | ❌ 无（ACID 保证） | ⚠️ 有风险 | ❌ 无（ZAB 强一致） | ❌ 无 |
| **锁续期** | ❌ 需自己实现 | ❌ 需自己实现（Redisson 有 watchdog） | ❌ session keepalive 自动过期但不续期 | ✅ Curator 自动续期 |
| **公平性** | ❌ 无天然保证 | ❌ 自旋竞争 | ✅ 顺序节点天然 FIFO | ✅ 同 ZK |
| **阻塞等待** | ⚠️ 依赖 FOR UPDATE 锁等待 | ✅ 可 BLPOP 或自旋 | ✅ 前驱 watch + park/unpark | ✅ `lock(long, TimeUnit)` |
| **代码复杂度** | 低（一条 SQL） | 中（Lua + 重试逻辑） | 高（前驱 watch + LockSupport） | 低（一行 Curator API） |
| **生产成熟度** | ⚠️ | ⚠️ | ⚠️ | ✅ |
| **引入新中间件** | ❌ | ✅ | ✅ | ✅ |
| **本仓库模块** | Distributed-Lock-Mysql | Distributed-Lock-Redis | Distributed-Lock-Zookeeper | Distributed-Lock-Zookeeper-Curator |

### 3.2 方案 A：MySQL 悲观锁

**核心原理**：建表 `distributed_lock(lock_key, expire_time, client_id, ...)`，加唯一索引 `(lock_key)`。抢锁 = `INSERT INTO` 一条记录（唯一索引冲突 = 抢锁失败）；释放 = `DELETE` 这条记录；过期重抢 = 额外查询 `expire_time < NOW()` 的行再抢。

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `DistributedLockTool` | static 工具类 | `lock(key, expireMs, clientId)` / `unLock(key, clientId)` |
| `AppApplicationController` | Controller | HTTP `/lock` `/unlock` 演示接口 |

**Maven 依赖**：`spring-boot-starter-jdbc` · `mysql-connector-j` · `HikariCP`

**中间件拓扑**：单实例 MySQL 8.0.23，锁表 `distributed_lock`（唯一索引 `lock_key`），数据库 `distributed_lock_mysql`。

**本仓库 IntegrationTCase**：`SpringBootDistributedLockMysqlIntegrationTCase`（1/1 通过，门禁：Socket → MySQL 3307 + 库存在）

### 3.3 方案 B：Redis SETNX + Lua

**核心原理**：一条原子命令抢锁 `SET lockKey clientId NX PX expireMs`（key 不存在才设置 + 毫秒级 TTL）；Lua 脚本原子解锁（先 `GET` 校验 clientId，匹配才 `DEL`，防止进程 A 误删进程 B 的锁）。

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `DistributedLockRedisTool` | static 工具类 | `lock()` 带重试 / `tryLock()` 带超时等待 / `unLock()` Lua 原子解锁 |
| `RedisConfig` | Config | `RedissonClient` Bean |
| `AppApplicationController` | Controller | HTTP 演示接口 |

**Maven 依赖**：`spring-boot-starter-data-redis` · `commons-pool2`（Lettuce 连接池）· `hutool-all` · `gson`

**中间件拓扑**：单实例 Redis 6.2.17，String key = `{lockKey}`，value = clientId，TTL = 毫秒。

**本仓库 IntegrationTCase**：`SpringBootDistributedLockRedisIntegrationTCase`（2/2 通过：lock + tryLock，门禁：Socket → Redis 6380）

### 3.4 方案 C：ZK 原生临时顺序节点

**核心原理**：在 `/distributed_lock/{lockKey}/` 下创建临时顺序节点（如 `seq-000001`）。每个新节点只监听自己的**前一个**节点（避免惊群）。前驱节点被删除（unlock）→ watcher 触发 → `LockSupport.unpark()` → 检查自己是不是最小序号 → 是的话持锁。

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `DistributedLockZookeeperTool` | static 工具类 | `lock()` 创建顺序节点 + 前驱 watch + park；`unLock()` 删除当前节点 |
| `ZookeeperConfig` | Config | `ZooKeeper` Client Bean 创建 + 连接配置 |
| `JsonTool` | 工具 | ZK 节点值 JSON 序列化 |
| `AppApplicationController` | Controller | HTTP 演示接口 |

**Maven 依赖**：`org.apache.zookeeper:zookeeper` · `hutool-all` · `gson`

**中间件拓扑**：单实例 Zookeeper 3.9.5，锁路径 `/distributed_lock/{lockKey}/seq-XXXXX`，节点顺序号 = FIFO 顺序。

**本仓库 IntegrationTCase**：`SpringBootDistributedLockZookeeperIntegrationTCase`（1/1 通过，门禁：Socket → ZK 2182）

### 3.5 方案 D：ZK Curator `InterProcessMutex`

**核心原理**：Curator 是 Apache 孵化的 Zookeeper 客户端库（Netflix 开源）。`InterProcessMutex` 底层实现等价于 ZK 原生临时顺序节点模式，但额外解决了**重连安全**（session expired 后自动重连）、**自动续期**（Curator ConnectionStateListener + 心跳保活）、**连接管理**（Bean 生命周期 start/close）等生产级痛点。

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `CuratorConfiguration` | Config | 创建 `CuratorFramework` Bean（连接 3 节点 ZK） |
| `DistributedLockZookeeperCuratorTool` | 工具类 | 封装 `CuratorFramework.createInterProcessMutex()` |
| `AppApplicationController` | Controller | HTTP 演示接口 |

**Maven 依赖**：`curator-framework` · `curator-recipes`（含 `InterProcessMutex`）· `org.apache.zookeeper:zookeeper` · `hutool-all`

**中间件拓扑**：ZK 3 节点集群（Curator 场景推荐集群以验证高可用），`connectString` = `127.0.0.1:2182,127.0.0.1:2183,127.0.0.1:2184`。

**本仓库 IntegrationTCase**：`SpringBootDistributedLockZookeeperCuratorIntegrationTCase`（2/2 通过，门禁：Socket → ZK 2182/2183/2184，Leader 选举验证：zk2183 = leader，zk2182/zk2184 = follower）

---

## 四、生产边界条件分析

### 4.1 原子性保证机制

| 方案 | 机制 | 安全性 |
|------|------|--------|
| MySQL | 唯一索引 + 事务隔离级别 | ACID 保证，不会出现两个客户端同时持锁 |
| Redis | `SET NX PX` 是 Redis 单线程模型下的原子操作；Lua 脚本在 Redis 内也是原子执行 | ✅ 安全，但 Redis 主从切换时锁 key 可能未同步到新主节点 |
| ZK 原生 | ZAB 共识协议保证临时顺序节点创建的线性化 | ✅ 强一致 |
| Curator | 同 ZK，额外在客户端做了重连安全处理 | ✅ 强一致 + 重连安全 |

### 4.2 锁续期与可靠性

| 方案 | 续期机制 | 风险点 |
|------|----------|--------|
| MySQL | ❌ 无。锁的释放依赖 `DELETE` 或 `expire_time` 过期 | 长事务可能在未完成时被 TTL 过期抢走 |
| Redis | ❌ 本模块无。Redisson 有 watchdog（默认 30s 检查 session） | 主从切换丢锁：主节点 SETNX 成功但锁 key 未同步到从节点主就挂了 → 新主节点没有锁 key → 另一个客户端能抢到 |
| ZK 原生 | ⚠️ session keepalive 自动过期临时节点，但**不会续期 session** | session 超时 = 临时节点被删除 = 锁丢失。长事务场景要调大 `sessionTimeoutMs` |
| Curator | ✅ Curator 自动续期 session | 持锁线程本身必须在 sessionTimeout 内完成 |

### 4.3 公平性与阻塞语义

**FIFO 公平性**只有 ZK 系列能天然提供——顺序节点的序号就是排队顺序，前驱节点删除后自动轮到自己。

| 方案 | 阻塞机制 | 公平性 |
|------|----------|--------|
| MySQL | `SELECT ... FOR UPDATE` 依赖 MySQL 锁等待机制 | ❌ 非公平 |
| Redis | 自旋轮询 + `Thread.sleep` 或 `BLPOP` 消息队列 | ❌ 自旋竞争，无顺序保证 |
| ZK 原生 | 前驱节点 watch + `LockSupport.park/unpark` | ✅ FIFO |
| Curator | 同 ZK，额外处理了 session 断开时的 watch 重注册 | ✅ FIFO |

### 4.4 踩坑速查

| 问题 | 根因 | 修复 | 影响方案 |
|------|------|------|----------|
| MySQL `batch_readline` 导致 init SQL 崩溃 | bind mount `.sql` + MySQL 8.0.23 不兼容 | `docker exec -i mysql < init.sql` 手动执行 | MySQL |
| H2 Driver 抢占 MySQL URL | classpath 残留 H2 test scope 依赖 | 删除 H2 + 强制 `driver-class-name=com.mysql.cj.jdbc.Driver` | MySQL |
| `SETNX` + `EXPIRE` 两步非原子 | 进程 crash 后 `EXPIRE` 不执行 → 锁永远不释放 | 用 `SET NX PX` 一条命令 | Redis |
| Lua 解锁非原子（GET → 比较 → DEL 三步） | 中间 TTL 过期、锁被别人抢走时会误删新锁 | Lua 脚本内原子执行整个 compare-and-delete | Redis |
| ZK session expired | 客户端重连后临时节点被删除 | Curator 有 ConnectionStateListener 兜底；原生需自己处理 | ZK |
| ZK 前驱 watch 惊群 | 每个等待者都 watch 同一个锁节点 | 只 watch 自己的**前一个**节点（本模块正确实现） | ZK |

---

## 五、选型矩阵（总结）

### 5.1 按业务场景推荐

```
场景 A：新系统，已有 ZK 集群
  → Curator InterProcessMutex ✅ （成熟、可靠、自动续期、FIFO）
  → Redisson RLock              （需额外 Redis + 注意主从丢锁）

场景 B：新系统，已有 Redis（无 ZK）
  → Redisson RLock ✅ （watchdog 续期、可重入、性能高）
  → SETNX + Lua + 自实现续期   （学习目的可用）

场景 C：已有 MySQL，零新组件预算
  → MySQL 悲观锁 ⚠️ （粗粒度、非重入、需自实现续期）

场景 D：学习目的，理解锁原理
  → ZK 原生临时顺序节点 ✅ （本仓库有完整实现，含前驱 watch 和 park/unpark）
  → Redis SETNX + Lua        （另一个模块，理解 Lua 原子性）
  → Curator                  （对照看封装掉了哪些边界条件）
```

### 5.2 Trade-off 对比表

| 维度 | Curator | Redis SETNX/Lua | MySQL | ZK 原生 |
|------|---------|-----------------|-------|---------|
| 生产就绪度 | ✅ | ⚠️ 需自己补续期 | ⚠️ | ❌ 学习目的 |
| 自动续期 | ✅ | ❌ | ❌ | ❌ |
| FIFO 公平 | ✅ | ❌ | ❌ | ✅ |
| 丢锁风险 | ❌ | ⚠️ 主从切换 | ❌ | ❌ |
| 代码量（锁实现） | ~50 行 | ~100 行 | ~50 行 | ~300 行 |
| 引入新中间件 | ZK | Redis | 无 | ZK |

### 5.3 落地 Checklist

**如果决定用 Curator（推荐）**：

- [ ] Curator 5.x 不是 4.x（4.x 已停止维护）
- [ ] `CuratorFramework.start()` 和 `close()` 在 Bean 生命周期正确调用
- [ ] `sessionTimeoutMs` 生产环境 ≥ 30s（Curator 默认 60s）
- [ ] 连接配置：`connectTimeoutMs` / `sessionTimeoutMs` / `connectionTimeoutMs`
- [ ] Curator 集群模式下至少 3 个 ZK 节点（zk-cluster override 已配置）

**如果决定用 Redis SETNX + Lua**：

- [ ] `SET key value NX PX expireMs` 必须一条命令（两步 `SETNX` + `EXPIRE` 是经典陷阱）
- [ ] unlock 必须 Lua 原子（`GET` 比较 + `DEL` 不能分两步）
- [ ] 必须自己实现锁续期（或用 Redisson watchdog）
- [ ] 生产环境建议 Redis Sentinel/Cluster（但要理解主从丢锁风险）

---

## 六、参考资料

- [Apache Curator 官方文档](https://curator.apache.org/) — Framework 连接管理 + Recipes 目录
- [Curator InterProcessMutex](https://curator.apache.org/curator-recipes/distributed-lock.html) — 锁 API 和实现原理
- [Zookeeper 官方 Wiki: Recipes - Locks](https://zookeeper.apache.org/doc/r3.9.0/recipes.html#sc_recipes_Locks) — ZK 锁的标准实现，本模块的原型
- [Redisson Wiki: Distributed Locks](https://github.com/redisson/redisson/wiki/8.-distributed-locks-and-synchronizers) — Redisson watchdog 续期机制详解
- [Martin Kleppmann: How to do distributed locking (2016)](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) — 经典批判：RedLock 在异步网络下有安全边界
- [Antirez: RedLock 算法](http://antirez.com/news/77) — Redis 作者提出的多节点方案
- [Martin Kleppmann: Is Redlock safe?](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) — RedLock 安全性争议

---

## 附录：本仓库 4 个模块 SOP 命令

```bash
# MySQL 悲观锁
./test-env/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Mysql
# 需要 profile: mysql

# Redis SETNX + Lua
./test-env/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Redis
# 需要 profile: redis

# ZK 原生临时顺序节点
./test-env/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Zookeeper
# 需要 profile: zookeeper

# ZK Curator InterProcessMutex（3 节点集群）
./test-env/scripts/run-integration.sh --override zk-cluster --module SpringBoot-Distributed-Lock-Zookeeper-Curator
# 需要 profile: zookeeper + override: zk-cluster
```

---

## 变更记录

| 日期 | 变更 |
|------|------|
| 2026-12-06 | v1.0 初稿，从 5 份拆分文档合并重构为一份报告 |
