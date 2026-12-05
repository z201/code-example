# Zookeeper Curator 分布式锁

> 模块：`SpringBoot-Distributed-Lock-Zookeeper-Curator` · 中间件：Zookeeper 3.9 集群 (Curator 5.9.0) · 调研日期：2026-12-06

---

## 1. 命题定义

### 1.1 一句话命题

如何用 Apache Curator 的 `InterProcessMutex` 在 Zookeeper 集群上实现自动续期、重连安全的分布式互斥锁。

### 1.2 背景与动机

Curator 是 Netflix 开源、Apache 孵化的 Zookeeper 客户端库，封装了连接管理、重试策略、session 续期、分布式锁、服务发现等生产级基础设施。`InterProcessMutex` 是 Curator 提供的标准可重入互斥锁，底层实现原理等价于 ZK 原生的临时顺序节点模式，但解决了原生 API 的多个生产级痛点。

### 1.3 成功 / 失败标准

| 指标 | 目标 | 度量方式 |
|------|------|----------|
| 互斥性 | 多客户端抢锁只有一个成功 | IntegrationTCase `2/2` 通过 |
| 自动续期 | 持锁线程长时间运行不丢锁 | Curator 默认 10s 检查 session |
| 重连安全 | ZK 集群选举后锁行为不异常 | Curator ConnectionStateListener |

---

## 2. 候选方案对比

### 2.1 候选方案

| 方案 | 核心机制 | 自动续期 | 重连安全 | 生产成熟度 | 本模块选了吗 |
|------|----------|---------|----------|-----------|-------------|
| A. ZK 原生临时顺序节点 | 手写前驱 watch + park | ❌ | ❌（需自己处理 session 过期） | ⚠️ | ❌（另一个模块） |
| B. Curator `InterProcessMutex` | 同原生，客户端封装 | ✅ Curator 保证 | ✅ 内置重连策略 | ✅ | ✅ |
| C. Redisson RLock | Redis SETNX + watchdog | ✅ watchdog | ⚠️ 主从切换丢锁 | ✅ | ❌ |
| D. MySQL 悲观锁 | 建表 + INSERT | ❌ | ❌ | ⚠️ | ❌ |

### 2.2 决策日志

| # | 决策 | Why | 放弃的方案 |
|---|------|-----|-----------|
| D1 | Curator 5.x（不是 4.x） | 5.9.0 支持 Zookeeper 3.9.x，客户端更稳定 | Curator 4.2.0（旧版本，2018 年停止维护） |
| D2 | Curator 作为 Spring Bean 注入 | 自动管理生命周期（@Bean init/destroy） | 手动创建 CuratorFramework 实例 |
| D3 | `DistributedLockZookeeperCuratorTool` 封装一层 | 对上层统一 lock/unlock 接口 | 直接在 Controller 里调 Curator API |
| D4 | 用 Curator 做 ZK 集群（3 节点） | 原生单节点也能跑 Curator，但集群才能验证高可用 | 单节点（Curator 3.5+ 推荐集群） |

---

## 3. 架构设计

### 3.1 组件结构

| 组件 | 类型 | 职责 |
|------|------|------|
| `CuratorConfiguration` | Config | 创建 `CuratorFramework` Bean（连接 3 节点 ZK） |
| `DistributedLockZookeeperCuratorTool` | 工具类 | 对 `CuratorFramework.createInterProcessMutex()` 再封装 |
| `AppApplicationController` | Controller | HTTP 接口演示 |
| `AppApplication` | Main | SpringBoot 启动入口 |

### 3.2 Maven 依赖

| 依赖 | scope | 用途 |
|------|-------|------|
| `curator-framework` | compile | Curator 核心：连接管理、重试策略 |
| `curator-recipes` | compile | Curator Recipes：分布式锁等高层抽象 |
| `org.apache.zookeeper:zookeeper` | compile | ZK Client（Curator 底层依赖） |
| `hutool-all` | compile | 工具辅助 |

### 3.3 中间件拓扑

```
ZK 3 节点集群（Curator 场景）

端口: 临时栈 2182 / 2183 / 2184
      Curator connectString: 127.0.0.1:2182,127.0.0.1:2183,127.0.0.1:2184
角色: zk2183 = Leader（通过 ruok 检查）
      zk2182 / zk2184 = Follower

锁路径: /curator/lock/{lockKey}/*
       Curator 内部的实现 ≈ 临时顺序节点 + 前驱 watch + FIFO 语义
       但 Curator 额外处理了 session 续期和重连恢复
```

---

## 4. 实验设计

### 4.1 集成测试设计

| IntegrationTCase | 验证链路 | 中间件 |
|------------------|----------|--------|
| `SpringBootDistributedLockZookeeperCuratorIntegrationTCase` | HTTP → `DistributedLockZookeeperCuratorTool` → Curator → ZK 集群 | ZK 3 节点 |

### 4.2 run-integration.sh SOP

```bash
cd test-env/scripts
./run-integration.sh --override zk-cluster --module SpringBoot-Distributed-Lock-Zookeeper-Curator
```

所需 profile：`zookeeper` + override `zk-cluster`（3 节点）

---

## 5. 实验结果

### 5.1 通过情况

| 指标 | 结果 |
|------|------|
| IntegrationTCase 通过 | 2 / 2 ✅ |
| ZK 集群健康检查 | 3 节点全部 ruok → imok |
| Leader 选举 | zk2183 Mode: leader |

---

## 6. 结论

### 6.1 可行性判定

✅ **生产就绪**。Curator `InterProcessMutex` 是本仓库 4 种锁方案中**生产级成熟度最高**的一个。

### 6.2 生产落地建议

- **Curator 5.x 是当前主线**：4.x 已停止维护，5.x 支持 ZK 3.5+，API 更清晰
- **连接配置要点**：`CuratorFrameworkFactory.builder()` 需配置 `connectTimeoutMs` / `sessionTimeoutMs` / `connectionTimeoutMs`，生产环境 sessionTimeout 建议 ≥ 30s
- **锁续期 Curator 自动做**：但持锁线程本身必须在 sessionTimeout 内完成，Curator 不会帮你延长业务执行时间
- **公平锁默认开启**：`InterProcessMutex` 是 FIFO 公平锁，如果不需要公平性可以考虑 `InterProcessSemaphoreV2`
- **Spring Boot 下注意 disconnect**：`CuratorFramework.start()` 和 `close()` 必须在 Bean 生命周期内正确调用

### 6.3 与同场景方案的 Trade-off（生产选择矩阵）

```
场景 A：新系统，已有 ZK 集群
  → Curator InterProcessMutex ✅ （成熟、可靠、自动续期）
  → Redisson RLock              （需额外 Redis + 注意主从丢锁）

场景 B：新系统，已有 Redis（无 ZK）
  → Redisson RLock ✅ （watchdog 续期、可重入、性能高）
  → MySQL 悲观锁              （最低成本但功能最弱）

场景 C：已有 MySQL，零新组件预算
  → MySQL 悲观锁 ⚠️ （粗粒度、非重入、需自实现续期）

场景 D：学习目的，理解锁原理
  → ZK 原生临时顺序节点 ✅ （本仓库有完整实现）
  → Redis SETNX + Lua        （另一个模块）
```

---

## 7. 参考资料

- [Apache Curator 官方文档](https://curator.apache.org/) — Framework 连接管理 + Recipes 目录
- [Curator InterProcessMutex](https://curator.apache.org/curator-recipes/distributed-lock.html) — 锁 API 和实现原理
- [Zookeeper 3.9 Release Notes](https://zookeeper.apache.org/doc/r3.9.0/zookeeperReleases.html) — 与 Curator 5.x 的版本对齐

---

## 与 ZK 原生模块的对比（同仓库）

| 维度 | 本模块 (Curator) | ZK 原生模块 |
|------|-----------------|-------------|
| 生产可用 | ✅ | ❌ 学习目的 |
| 自动续期 | ✅ Curator 保证 | ❌ ZK session 靠心跳 |
| 重连安全 | ✅ ConnectionStateListener | ❌ session expired 后临时节点丢了 |
| 公平性 | ✅ FIFO（同） | ✅ FIFO（同） |
| 代码量（锁实现） | ~50 行（Curator API） | ~300 行（自己写前驱 watch + park/unpark） |
| 学习价值 | 低（看不懂 Curator 内部） | 高（完整展示锁原理） |
| 依赖 | curator-framework + curator-recipes | org.apache.zookeeper |
