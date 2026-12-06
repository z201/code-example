# 延迟队列技术组件调研报告

> **文档类型**：场景报告 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Delayed-Message-Queue（Webflux 内存版）· SpringBoot-Redis-Delayed-Queue（Redis ZSet 版）
> **SOP 配套**：`test-env/scripts/run-integration.sh --module <模块名>`
> **可复现性**：✅ 两个模块均可一键跑通

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| DelayQueue | `java.util.concurrent.DelayQueue` | JDK 内存优先队列，元素实现 `Delayed` 接口 |
| ZSet | Redis sorted set | 用 score 存储到期时间戳，member 存业务 ID |
| RDB/AOF | Redis 持久化机制 | ZSet 数据宕机恢复依赖 Redis 自身持久化 |
| 死信队列 | Dead Letter Queue | Redis 方案每秒扫描可能漏处理的边界 |

---

## 二、执行摘要

### 2.1 一句话结论

延迟队列有两种完全不同的实现思路：**内存 DelayQueue**（JDK 原生、零依赖、进程内生效但宕机丢失）vs **Redis ZSet + 定时扫描**（跨进程共享、Redis 持久化但有扫描延迟）。本仓库两份报告同一命题的两种实现，横向对比价值极高。

### 2.2 选型建议速查表

| 业务场景 | 推荐方案 | 理由 |
|----------|----------|------|
| 单实例微服务、延迟短、可丢 | JDK DelayQueue ✅ | 零新组件、take() 阻塞精准 |
| 多实例分布式、延迟长、不可丢 | Redis ZSet + 扫描 ✅ | 跨进程、Redis 持久化兜底 |
| 生产级高可靠 | RocketMQ/RabbitMQ 延迟消息 | 本仓库两方案都不满足 |

### 2.3 关键洞察

1. **JDK DelayQueue 靠 `take()` 阻塞**，到期自动唤醒——但只能在同一个 JVM 内，多实例要每个实例都处理同一条消息
2. **Redis ZSet 靠每秒 `rangeByScore` 扫描**，是**轮询模式**而非阻塞——到期到执行之间有最多 1 秒延迟
3. **两边都没持久化业务数据**：内存版进程挂了 DelayQueue 清空；Redis 版只存订单 ID + 到期时间，不存完整业务对象

---

## 三、背景与动机

### 3.1 命题定义

如何在 SpringBoot 应用中实现延迟队列——在指定时间点自动触发超时订单处理、定时任务执行等场景。

### 3.2 为什么调研

延迟队列是秒杀超时订单、优惠券到期、限时活动关闭等业务的基础组件。没有中间件时用 JDK DelayQueue，有 Redis 时可以做分布式版本。两种实现覆盖"单机够用"到"分布式可用"的完整光谱。

### 3.3 本仓库涉及的模块

| 模块 | 技术路线 | 核心类 | 依赖 |
|------|----------|--------|------|
| Delayed-Message-Queue | JDK DelayQueue 内存版 | `DelayOrderImpl` | `spring-boot-starter-webflux` |
| Redis-Delayed-Queue | Redis ZSet + 定时扫描 | `DelayOrderImpl` | `spring-boot-starter-data-redis` |

### 3.4 成功 / 失败标准

| 指标 | 目标 | 度量方式 |
|------|------|----------|
| 到期触发 | 延迟时间到点后自动执行 | IntegrationTCase 验证 |
| 精确性 | 触发时间 ≤ 理论延迟 + 误差 | take() 阻塞精确；ZSet 扫描 1s 内 |
| 多实例安全 | 不重复处理同一条消息 | Redis 版天然不重复（只有一份 ZSet） |

---

## 四、候选方案横向对比

### 4.1 对比总表

| 维度 | JDK DelayQueue（内存版） | Redis ZSet + 扫描（分布式版） |
|------|--------------------------|-------------------------------|
| 数据结构 | `java.util.concurrent.DelayQueue<DelayOrderI>` | Redis ZSet（score=到期毫秒时间戳, member=dataId） |
| 触发机制 | 启动线程阻塞 `DELAY_QUEUE.take()`，到期自动返回 | 启动线程 `while(true) { Thread.sleep(1000); rangeByScore(0, now) }` |
| 精确性 | ✅ 阻塞模式，take() 精确到纳秒级 | ⚠️ 轮询模式，最多 1 秒延迟 |
| 跨进程 | ❌ 每个 JVM 独立一份队列 | ✅ 所有实例共享同一个 ZSet key |
| 宕机恢复 | ❌ 进程 crash 后队列清空 | ✅ 依赖 Redis RDB/AOF 持久化 |
| 依赖 | 仅 JDK + SpringBoot-Webflux（`CommandLineRunner`） | SpringBoot-Data-Redis + Lettuce 连接池 |
| 存储完整业务对象 | ✅ DelayOrderImpl 完整对象 | ❌ 只存 dataId，业务数据在别处 |
| 删除/查询 | `remove(dataId)` 遍历队列 | `ZSet.remove()` + `zScan()` |
| Controller 接口 | `add/{id}` `del/{id}` `list` | 同样的三个接口（统一约定） |

### 4.2 JDK DelayQueue（SpringBoot-Delayed-Message-Queue）

**核心原理**：`DelayOrderImpl implements DelayOrderI extends Delayed`，`getDelay(TimeUnit)` 返回剩余毫秒。队列启动后创建一个线程 `while(true) { data = DELAY_QUEUE.take(); process(data); }`，take() 阻塞直到到期元素可用。

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `DelayOrderImpl` | 业务实现 | `addToDelayQueue(OrderBo)` 计算到期时间 + 构造 `DelayItem` |
| `AppApplication` | Main | SpringBoot 启动 + `CommandLineRunner` 启动消费线程 |
| `AppController` | Controller | HTTP 增/删/查接口 |

**Maven 依赖**：`spring-boot-starter-webflux`（`CommandLineRunner`）· `gson` · `hutool-core`

**中间件**：无。纯内存。

**实验结果**：IntegrationTCase 通过（本模块 L1 Mock 可跑，L3 真跑需要启动线程就绪）

### 4.3 Redis ZSet + 扫描（SpringBoot-Redis-Delayed-Queue）

**核心原理**：入队 = `opsForZSet().add("order:delay", dataId, expireTimeMs)`。到期处理线程每秒执行 `rangeByScore(key, 0, System.currentTimeMillis(), 0, Integer.MAX_VALUE)` 获取到期集合，然后 `ZSet.remove` 标记已处理。

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `DelayOrderImpl` | 业务实现 | `addToOrderDelayQueue(OrderBo)` 写 ZSet |
| `AppApplication` | Main | 启动时创建定时扫描线程 |
| `RedisConfig` | Config | Lettuce 连接池配置 |

**Maven 依赖**：`spring-boot-starter-data-redis` · `commons-pool2`（Lettuce 连接池）· `gson` · `hutool-core`

**中间件拓扑**：单实例 Redis 6.2.17，ZSet key = `order:delay`

**实验结果**：IntegrationTCase 通过（L3，门禁：Socket → Redis 6380）

---

## 五、实验设计

### 5.1 可复现性检查清单

- [ ] JDK DelayQueue 版：`./test-env/scripts/run-integration.sh --module SpringBoot-Delayed-Message-Queue`（profile 无中间件）
- [ ] Redis 版：`./test-env/scripts/run-integration.sh --module SpringBoot-Redis-Delayed-Queue`（profile `redis`）
- [ ] 预期结果：IntegrationTCase 全部通过，消费线程正常启动

---

## 六、生产边界条件分析

### 6.1 JDK DelayQueue 的边界

| 问题 | 影响 |
|------|------|
| 进程 crash 队列全丢 | 不可用于关键业务（订单超时等需持久化兜底） |
| 每个实例独立一份队列 | 多实例部署时每条消息可能被 N 个实例都 take() 到？不——每个实例都独立消费 |
| 内存溢出 | 队列元素数没有硬限制，需自己设容量或定期清理 |
| 阻塞 take() 吞线程 | 高并发场景下每个定时队列要一个线程，需要线程池管理 |

### 6.2 Redis ZSet + 扫描的边界

| 问题 | 影响 | 修法 |
|------|------|------|
| 轮询 1 秒延迟 | 业务需要秒级精度时不满足 | 调小扫描间隔（但 Redis 压力增大） |
| 扫描到多个到期项 | 一次性全取出来处理，可能阻塞后续扫描 | 每次取固定批次 `rangeByScore(key, 0, now, 0, batchSize)` |
| 处理失败重复 | 扫描 → remove 两步非原子，处理 crash 后消息丢失或重复 | 改成 Lua 脚本原子 "rangeByScore + remove" 或用 Lua 遍历 |
| Redis 宕机 | ZSet 数据靠 RDB/AOF 恢复，可能丢失最近几秒 | AOF appendfsync everysec 模式 |

### 6.3 踩坑速查

| 问题 | 根因 | 修法 |
|------|------|------|
| Redis 版多实例重复扫描 | 每个实例都每秒扫一遍同一个 ZSet | 单实例消费模式或 Redis 分布式锁消费 |

---

## 七、选型矩阵

### 7.1 按业务场景推荐

```
场景 A：秒杀订单超时取消（单实例微服务，延迟 15 分钟，可容忍极少量丢失）
  → JDK DelayQueue ✅ take() 阻塞比 Redis 扫描精确

场景 B：多实例分布式限时活动关闭（延迟 1 小时，不能重复处理）
  → Redis ZSet + 扫描 + 分布式锁消费 ✅

场景 C：高可靠延迟消息（支付 30 分钟自动关闭）
  → 不用本仓库方案，上 RocketMQ / RabbitMQ 原生延迟消息
```

### 7.2 Trade-off 对比表

| 维度 | JDK DelayQueue | Redis ZSet + 扫描 |
|------|----------------|-------------------|
| 精确性 | ✅ 阻塞模式 | ⚠️ 轮询最多 1 秒 |
| 跨进程 | ❌ | ✅ |
| 宕机恢复 | ❌ 清空 | ⚠️ 依赖 RDB/AOF |
| 生产可靠 | ❌ | ⚠️ 需补原子消费 |
| 引入新中间件 | 无 | Redis |
| 复杂度 | 低 | 中 |

### 7.3 落地 Checklist（Redis ZSet 版）

- [ ] `rangeByScore` + `ZSet.remove` 改成 Lua 原子脚本（防 crash 后丢失）
- [ ] 每次扫描取固定批次，不要一次性全取
- [ ] 处理逻辑放在独立线程池，不要阻塞扫描循环
- [ ] Redis 配置 AOF appendfsync everysec

---

## 八、参考资料

- [Redis 官方: 如何用 Redis 做延迟队列](https://redis.io/docs/manual/patterns/distributed-locks/) — ZSet 模式的原始思路
- [美团技术团队: 延迟队列实现方案对比](https://tech.meituan.com/2016/09/01/delayqueue.html)

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿 |
