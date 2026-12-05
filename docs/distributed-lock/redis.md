# Redis 分布式锁

> 模块：`SpringBoot-Distributed-Lock-Redis` · 中间件：Redis 6.2 · 调研日期：2026-12-06

---

## 1. 命题定义

### 1.1 一句话命题

如何用 Redis `SET NX PX` 原子操作 + Lua 脚本实现分布式互斥锁，支持重试 + 阻塞等待 + 安全释放。

### 1.2 背景与动机

Redis 内存 + 单线程模型让它天然适合做低延迟分布式锁。`SET key value NX PX expire` 是原子的抢锁原语，配合 Lua 脚本可以原子地判断锁归属 + 删除锁，避免误删别人的锁。

### 1.3 成功 / 失败标准

| 指标 | 目标 | 度量方式 |
|------|------|----------|
| 原子性 | 抢锁和解锁都不破坏互斥 | 多线程并发 IntegrationTCase |
| 安全释放 | 只能释放自己加的锁 | Lua 脚本校验 clientId |
| 自动过期 | 进程挂掉后锁自动释放 | TTL 到期 |

---

## 2. 候选方案对比

### 2.1 候选方案

| 方案 | 机制 | 原子性 | 安全释放 | 本模块选了吗 |
|------|------|--------|----------|-------------|
| A. `SETNX` + `EXPIRE` 两次命令 | 非原子，两步可能中间 crash | ❌ | ❌ | ❌ 经典陷阱 |
| B. `SET NX PX` 一条命令抢锁 + Lua 原子解锁 | 全链路原子 | ✅ | ✅ | ✅ |
| C. Redisson RLock | 客户端封装 + watchdog 续期 | ✅ | ✅ | ❌（同仓库另有 Redisson 模块） |
| D. RedLock 算法 | 多节点分散锁 | ⚠️ 存疑 | ✅ | ❌ |

### 2.2 决策日志

| # | 决策 | Why | 放弃的方案 |
|---|------|-----|-----------|
| D1 | 用 `SET key value NX PX ms` 一条命令抢锁 | 原子性：key 不存在才设置 + TTL | `SETNX` + `EXPIRE` 两步（进程 crash 后锁永远不释放） |
| D2 | Lua 脚本解锁：先 `GET` 校验 clientId 再 `DEL` | 防止进程 A 释放进程 B 的锁 | Python 版三命令（GET + 比较 + DEL，非原子） |
| D3 | 用 `hutool-all` 做工具辅助 | 学习目的引工具库，生产应按需 | — |
| D4 | 手写 `DistributedLockRedisTool` 不用 Redisson | 学习 Redis 锁的底层机制 | Redisson（Redisson 模块独立调研） |

---

## 3. 架构设计

### 3.1 组件结构

| 组件 | 类型 | 职责 |
|------|------|------|
| `DistributedLockRedisTool` | 工具类 | `lock()` 带重试 / `tryLock()` 带超时等待 / `unLock()` Lua 原子解锁 |
| `RedisConfig` | Config | `RedissonClient` Bean（额外配置） |
| `AppApplicationController` | Controller | HTTP 接口演示 |

### 3.2 Maven 依赖

| 依赖 | scope | 用途 |
|------|-------|------|
| `spring-boot-starter-data-redis` | compile | Lettuce 客户端 |
| `commons-pool2` | compile | 连接池（Lettuce 用） |
| `hutool-all` | compile | 工具辅助 |
| `gson` | compile | JSON 序列化 |

### 3.3 中间件拓扑

```
单实例 Redis 6.2.17

端口: 临时栈 6380 / 准生产 6379
锁实现: String key = {lockKey}, value = clientId, TTL = 毫秒
```

---

## 4. 实验设计

### 4.1 集成测试设计

| IntegrationTCase | 验证链路 | 中间件 |
|------------------|----------|--------|
| `SpringBootDistributedLockRedisIntegrationTCase` | HTTP → `DistributedLockRedisTool` → Redis | Redis 6 |

### 4.2 run-integration.sh SOP

```bash
cd test-env/scripts
./run-integration.sh --module SpringBoot-Distributed-Lock-Redis
```

所需 profile：`redis`

---

## 5. 实验结果

### 5.1 通过情况

| 指标 | 结果 |
|------|------|
| IntegrationTCase 通过 | 2 / 2 ✅（lock + tryLock） |
| 中间件健康检查 | Socket → Redis 6380 |

---

## 6. 结论

### 6.1 可行性判定

✅ **可行（有前提）**。锁续期和主从切换丢锁是必须理解的边界条件。

### 6.2 生产落地建议

- **必须自己实现锁续期**：本模块只演示基础锁，实际场景用 Redisson watchdog 或者客户端定时续期
- **禁用 Redis Sentinel/Cluster 的异步复制丢锁**：主节点加锁成功后，锁 key 还没同步到从节点主节点就挂了 → 新主节点没有锁 key → 另一个客户端又能抢锁
- **`SET NX PX` 必须一条命令**：两步 `SETNX` + `EXPIRE` 是经典陷阱，进程 crash 后锁永远不释放
- **unlock 必须 Lua 原子**：`GET` 比较 + `DEL` 不能分两步，否则中间 TTL 过期、锁被别人抢走时你会误删新锁

### 6.3 与同场景方案的 Trade-off

| 维度 | 本方案 (Redis SETNX) | Redisson RLock | MySQL | ZK Curator |
|------|---------------------|---------------|-------|------------|
| 生产就绪度 | ⚠️ 需自己补续期 | ✅ | ⚠️ | ✅ |
| 锁续期 | ❌ 无 | ✅ watchdog | ❌ 无 | ✅ |
| 公平性 | ❌ 自旋竞争 | ❌ 默认非公平 | ❌ | ✅ FIFO |
| 丢锁风险（主从切换） | ⚠️ 有 | ⚠️ 有 | ❌ 无（ACID） | ❌ 无（ZAB） |
| 学习目的适合度 | ✅ 懂底层 | ❌ 封装过重 | ✅ | ❌ |

---

## 7. 参考资料

- [Redisson Wiki: Distributed Locks](https://github.com/redisson/redisson/wiki/8.-distributed-locks-and-synchronizers) — 锁续期 watchdog 机制详解
- [Antirez: RedLock 算法](http://antirez.com/news/77) — Redis 作者提出的多节点方案
- [Martin Kleppmann: Is Redlock safe?](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) — 争议文章

---

> ⚠️ RedLock 算法的安全性在分布式系统论社区有争议。Kleppmann 证明了在异步网络下它会出现 split-brain 丢失锁保护的场景。工程上，**单节点 Redis + 合理 TTL + 自己实现续期** 在大多数场景够用，但绝不能用来保护资金或物理安全。
