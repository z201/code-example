# 分布式锁场景总览

> 同一个命题（"如何实现分布式互斥锁"）的 4 种技术方案横向对比。
> 本场景是项目中最适合做 benchmark 对比的一组——4 个模块各自选了完全不同的机制，但目标完全一致。

---

## 候选方案横向对比

| 维度 | MySQL 悲观锁 | Redis SETNX + Lua | ZK 原生临时顺序节点 | ZK Curator InterProcessMutex |
|------|-------------|-------------------|-------------------|------------------------------|
| **核心机制** | 建表 + `INSERT ... SELECT` 抢锁行 | `SETNX` + `expire` + Lua 原子解锁 | 临时顺序节点 → 前驱监听 | Curator 封装的标准锁实现 |
| **原子性保证** | MySQL 事务隔离级别 | Redis 单线程 + Lua | ZK ZAB 共识 | 同 ZK |
| **可靠性** | ⚠️ 主从切换可能丢锁 | ⚠️ RedLock 是补救但不完美 | ✅ 临时节点 + session 失效自动释放 | ✅ 同 ZK |
| **复杂度** | 低（一条 SQL） | 中（Lua 脚本 + 原子性设计） | 高（需要自己写监听 + wait） | 低（一行调用） |
| **阻塞语义** | ❌ 依赖 `FOR UPDATE` 锁等待 | ✅ 可以用 `BLPOP` 或自旋 | ✅ 原生前驱 wait | ✅ `lock(long, TimeUnit)` |
| **锁续期** | ❌ 需要自己实现心跳 | ⚠️ Redisson watchdog 机制 | ⚠️ session keepalive 自动过期但不续期 | ✅ Curator 自动续期 |
| **公平性** | 无天然保证 | 无天然保证 | ✅ 顺序节点天然 FIFO | ✅ 同 ZK |
| **中间件依赖** | MySQL（必须持久化） | Redis（内存即可） | Zookeeper（集群推荐） | 同 ZK |
| **本模块调研** | [mysql.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/mysql.md) | [redis.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/redis.md) | [zookeeper.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/zookeeper.md) | [curator.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/curator.md) |

---

## 选型建议速查

```
业务场景                          推荐方案
═══════════════════════════════════════════════════════════════════════
需要强一致、不允许丢锁             ZK Curator（inter-process-mutex）
                                   或 Redisson（watchdog 续期）

锁粒度粗、并发不高、已有 MySQL    MySQL 悲观锁（一张表搞定，零新组件）

追求低延迟、秒级 TTL 足够可靠      Redis SETNX + Lua（主从切换有风险）

已有 ZK 集群、需要 FIFO 公平性     ZK 临时顺序节点（自己实现可学习协议）
                                   Curator（生产推荐，稳定）

不推荐直接 ZK 原生实现（除非是学习目的） → Curator 更成熟
```

---

## 4 个模块一览

| 模块 | 调研文档 | 核心组件 | 中间件 | IntegrationTCase 门禁 |
|------|----------|----------|--------|----------------------|
| Distributed-Lock-Mysql | [mysql.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/mysql.md) | `DistributedLockTool` | MySQL 8 | Socket → MySQL 3307 + 库 `distributed_lock_mysql` |
| Distributed-Lock-Redis | [redis.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/redis.md) | `DistributedLockRedisTool` + `RedisConfig` | Redis 6 | Socket → Redis 6380 |
| Distributed-Lock-Zookeeper | [zookeeper.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/zookeeper.md) | `DistributedLockZookeeperTool` + `ZookeeperConfig` | ZK 3.9 | Socket → ZK 2182 |
| Distributed-Lock-Zookeeper-Curator | [curator.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/curator.md) | `DistributedLockZookeeperCuratorTool` + `CuratorConfiguration` | ZK 3.9 集群 | Socket → ZK 2182/2183/2184 |
