# Redis 分布式锁技术组件调研报告

> **文档类型**：场景报告 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Distributed-Lock-Redis（手写 SETNX+Lua）· SpringBoot-Redisson（redisson-spring-boot-starter）
> **SOP 配套**：`test-env/scripts/run-integration.sh --module <模块名>`
> **可复现性**：✅

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| SETNX | Redis `SET key value NX` | Not eXists only 原子设置 |
| PX | `SET key value PX expireMs` | 毫秒级过期时间 |
| Lua 原子解锁 | Redis Lua 脚本 | 防止误删别人的锁 |
| Redisson | Redis 客户端库 | Netty 异步 + watchdog 自动续期 |
| Watchdog | Redisson 看门狗 | 锁续期线程，默认 10s 检查一次 |

---

## 二、执行摘要

### 2.1 一句话结论

手写 `SETNX + Lua` 适合学习 Redis 锁原子性原理，但生产环境必须用 Redisson（或 RedLock）——因为**手写方案没有锁续期机制**，任何持有锁超过 TTL 的业务都会被自动抢走。

### 2.2 选型建议速查表

| 业务场景 | 推荐方案 | 理由 |
|----------|----------|------|
| 学习/原型验证 | 手写 SETNX + Lua ✅ | 理解原子性 + 可自主定制 |
| 生产环境 | Redisson RLock ✅ | watchdog 续期 + 可重入 + 支持主从/集群/sentinel |
| 多实例高可靠 | RedLock（Redisson 已实现）| 5 节点分散锁，丢锁概率极低 |

### 2.3 关键洞察

1. **锁续期是手写方案的致命缺陷**：`TTL = 30s` 意味着锁最多保持 30 秒，业务如果超过这个时间就会被抢走
2. **Redisson watchdog 解决了续期问题**：每 10s 检查，如果还在持锁就重置 TTL
3. **Lua 解锁脚本的顺序不能搞反**：先 GET 比 clientId，匹配才 DEL——反过来就会误删别人的锁

---

## 三、背景与动机

### 3.1 命题定义

如何用 Redis 实现分布式互斥锁。同命题两种不同实现路线对比：**手写原子操作** vs **成熟客户端库**。

### 3.2 涉及的模块

| 模块 | 技术路线 | 核心类 | 依赖 |
|------|----------|--------|------|
| Distributed-Lock-Redis | 手写 SETNX + Lua | `DistributedLockRedisTool` | `spring-boot-starter-data-redis`（Lettuce） |
| Redisson | redisson-spring-boot-starter | `RedisConfig` | `redisson-spring-boot-starter`（RedissonClient + Netty） |

### 3.3 成功 / 失败标准

| 指标 | 目标 | 度量方式 |
|------|------|----------|
| 互斥性 | 多实例同一 key 只有一个能拿到锁 | IntegrationTCase 多线程 |
| 原子性 | 抢锁和解锁都是原子操作 | SET NX PX / Lua 脚本 |
| 安全释放 | 只能释放自己加的锁 | Lua 脚本校验 clientId |
| 锁续期 | 长事务下锁不被自动释放 | Redisson watchdog |

---

## 四、候选方案横向对比

### 4.1 对比总表

| 维度 | 手写 SETNX + Lua | Redisson RLock |
|------|-------------------|----------------|
| 抢锁原子性 | `SET key value NX PX ms` ✅ 单命令 | 同 ✅ |
| 解锁原子性 | Lua: `if get(KEYS[1]) == ARGV[1] then del KEYS[1]` ✅ | Lua ✅ |
| 锁续期 | ❌ 无。TTL 到期自动释放 | ✅ watchdog（默认 10s 重置） |
| 可重入 | ❌ 不支持 | ✅ RLock 可重入 |
| 阻塞等待 | ✅ 自旋 `while !setIfAbsent` | ✅ `lock()` 阻塞 / `tryLock(timeout)` 非阻塞 |
| 连接模式 | Lettuce 同步 API | Netty 异步 + Lettuce 共存 |
| 主从/集群/sentinel | ❌ 无感知 | ✅ 自动适配 |
| 代码量（锁实现） | ~110 行 `DistributedLockRedisTool` | ~50 行 `RedisConfig`（核心锁由 Redisson 提供） |
| 学习价值 | ✅ 高（理解原子性 + Lua） | ❌ 封装过重 |
| 生产就绪 | ⚠️ 缺续期，自己补 | ✅ 完整 |

### 4.2 手写 SETNX + Lua（SpringBoot-Distributed-Lock-Redis）

**核心原理**：

抢锁（原子）：
```
SET lockKey clientId NX PX 30000
// 返回 OK = 抢到；nil = 已被别人持有
```

解锁（Lua 原子）：
```lua
if redis.call('get', KEYS[1]) == ARGV[1] then
    return redis.call('del', KEYS[1])
else
    return 0
end
```

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `DistributedLockRedisTool` | static 工具类 | `lock(key, expireMs, clientId)` / `tryLock(key, waitMs, expireMs, clientId)` / `unlock(key, clientId)` |
| `RedisConfig` | Config | Lettuce 连接池配置 |
| `AppApplicationController` | Controller | HTTP 演示接口 |

**Maven 依赖**：`spring-boot-starter-data-redis` · `commons-pool2`（Lettuce 连接池）· `hutool-all` · `gson`

**中间件**：单实例 Redis 6.2.17

**实验结果**：IntegrationTCase `SpringBootDistributedLockRedisIntegrationTCase`（1/1 通过）

### 4.3 Redisson RLock（SpringBoot-Redisson）

**核心原理**：Redisson 是基于 Netty 异步 API 的 Redis 客户端。`redisson-spring-boot-starter` 自动装配 `RedissonClient` Bean，直接 `client.getLock(lockKey)` 即可获得可重入锁对象。watchdog 机制：持锁线程每 10s 重置 TTL（默认 30s），直到锁被释放或线程停止心跳。

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `RedisConfig` | Config | 用 `@Value` 注入 spring.redis.host/port/password → `Redisson.create()` |
| `AppApplication` | Main | SpringBoot 启动 |

**Maven 依赖**：`redisson-spring-boot-starter`（版本由 Bom 管理）

**中间件**：单实例 Redis 6.2.17（Redisson 也支持 Sentinel/Cluster）

**与手写版的 RedisConfig 差异**：手写版配 Lettuce 连接池；Redisson 版创建 `RedissonClient`，底层是 Netty。

---

## 五、实验设计

### 5.1 可复现性检查清单

- [ ] 手写版：`./test-env/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Redis`（profile `redis`）
- [ ] Redisson 版：`./test-env/scripts/run-integration.sh --module SpringBoot-Redisson`（profile `redis`）
- [ ] 预期结果：IntegrationTCase 通过

---

## 六、生产边界条件分析

### 6.1 手写版的边界（致命缺陷）

| 问题 | 根因 | 生产影响 |
|------|------|----------|
| **没有锁续期** | SET NX PX 一次设置固定 TTL，之后不更新 | 业务 > TTL 时锁被释放，其他客户端能抢——同时两个客户端在执行 |
| **主从切换丢锁** | 主节点 SETNX 成功，锁 key 还没同步到从节点主就挂了 → 新主节点没有这个 key | 极小概率但存在，高一致要求不能用 |
| **自旋阻塞线程** | `while(!setIfAbsent)` 会占满一个线程 | 高并发下线程数爆炸 |

### 6.2 Redisson 版的边界

| 问题 | 根因 | 修法 |
|------|------|------|
| watchdog 依赖心跳 | 持锁线程 crash 后心跳停止 → watchdog 无法续期 → TTL 到自动释放 | 正常 crash 这是预期行为；异常阻塞（GC 停顿）可能有问题 |
| 主从切换丢锁 | 同手写版，理论上存在 | RedLock 算法（Redisson 已实现 `RedissonMultiLock`） |

### 6.3 踩坑速查

| 问题 | 根因 | 修法 |
|------|------|------|
| `setIfAbsent(value)` 后没有设 TTL | setIfAbsent 老版本 API 不支持 PX | 用 `opsForValue().setIfAbsent(value, timeout, unit)`（Redis 3.0+ 支持） |
| Lua 解锁非原子（GET → 比较 → DEL 三步） | TTL 在 GET 和 DEL 之间过期、锁被别人抢走 | 必须整条逻辑放 Lua 脚本里 |
| Redisson 硬编码 host | 迁移环境时要改代码 | 用 `@Value` 注入（本模块 RedisConfig 已修复） |

---

## 七、选型矩阵

### 7.1 按业务场景推荐

```
场景 A：学习 Redis 锁原子性原理
  → 手写 SETNX + Lua ✅ 完整实现 + Lua 脚本在源码里可以逐行看

场景 B：生产环境分布式互斥锁（Redis 基础设施已存在）
  → Redisson RLock ✅ watchdog 续期 + 可重入 + 主从/集群适配

场景 C：高一致、丢锁零容忍
  → RedLock（Redisson 已实现）或 ZK Curator

场景 D：简单互斥、不续期
  → 手写也够用（但还是推荐 Redisson 多花不了什么）
```

### 7.2 Trade-off 对比表

| 维度 | 手写 SETNX + Lua | Redisson RLock |
|------|-------------------|----------------|
| 生产就绪 | ❌ 缺续期 | ✅ |
| 自动续期 | ❌ | ✅ watchdog |
| 可重入 | ❌ | ✅ |
| 主从/集群 | ❌ | ✅ |
| 学习价值 | ✅ | ❌ |
| 代码量 | ~110 行 | ~50 行 |

### 7.3 落地 Checklist（Redisson 版）

- [ ] 用 `@Value` 注入 spring.redis 配置，不要硬编码 host/port/password
- [ ] 配置看门狗续期时间（默认 `lockWatchdogTimeout = 30000`）
- [ ] 持锁时间尽量短，长事务考虑拆分
- [ ] 高一致场景用 RedLock 或降级到 Curator

---

## 八、参考资料

- [Redisson Wiki: Distributed Locks](https://github.com/redisson/redisson/wiki/8.-distributed-locks-and-synchronizers) — watchdog 机制详解
- [Redis 官方: SET command](https://redis.io/docs/latest/commands/set/) — SET NX PX 原子性保证
- [Martin Kleppmann: How to do distributed locking (2016)](https://martin.kleppmann.com/2016/02/08/how-to-do-distributed-locking.html) — RedLock 批判

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿 |
