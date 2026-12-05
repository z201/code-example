# Zookeeper 原生分布式锁

> 模块：`SpringBoot-Distributed-Lock-Zookeeper` · 中间件：Zookeeper 3.9 · 调研日期：2026-12-06

---

## 1. 命题定义

### 1.1 一句话命题

如何用 Zookeeper 原生 API 创建临时顺序节点，实现前驱监听 + `LockSupport.park()` 阻塞等待的分布式互斥锁。

### 1.2 背景与动机

Zookeeper 提供 ZAB 协议保证强一致性，临时节点在 session 断开时自动删除，是做分布式锁最可靠的原语。Curator 已经封装好了成熟的锁实现，但直接用原生 ZK API 写一遍能深入理解：**顺序节点如何提供公平性、前驱监听如何实现阻塞、session 机制如何保证释放**。

### 1.3 成功 / 失败标准

| 指标 | 目标 | 度量方式 |
|------|------|----------|
| 互斥性 | 多客户端抢锁只有一个成功 | IntegrationTCase |
| 公平性 | FIFO 顺序（顺序节点天然保证） | 观察节点序号 |
| 自动释放 | session 断开 → 临时节点自动删除 | 手动 kill 客户端 |

---

## 2. 候选方案对比

### 2.1 候选方案

| 方案 | 核心机制 | 复杂度 | 本模块选了吗 |
|------|----------|--------|-------------|
| A. 临时顺序节点 + 前驱 watch + park/unpark | ZK 官方推荐模式 | 高 | ✅ |
| B. 持久节点 + `exists` 自旋检查 | 简单但低效 | 低 | ❌ 自旋轮询浪费 ZK |
| C. Curator `InterProcessMutex` | 封装方案，见 curator.md | 低 | ❌（另一个模块） |

### 2.2 决策日志

| # | 决策 | Why | 放弃的方案 |
|---|------|-----|-----------|
| D1 | 临时节点 + 顺序节点组合 | 临时节点保证 session 释放，顺序节点提供 FIFO | 持久节点 + exists 自旋（ZK 集群压力 + 无公平性） |
| D2 | `LockSupport.park/unpark` 做阻塞 | 前驱节点 watcher 触发时唤醒当前线程 | `CountDownLatch`（需要额外状态管理） |
| D3 | `DistributedLockZookeeperTool` close() 方法 | 释放客户端持有的 ZK 会话 | 不管理会话（让 ZK 自动 disconnect） |
| D4 | `ZookeeperConfig` 独立配置类 | 分离连接创建和锁逻辑 | 内嵌连接到 Tool 类 |

---

## 3. 架构设计

### 3.1 组件结构

| 组件 | 类型 | 职责 |
|------|------|------|
| `DistributedLockZookeeperTool` | 工具类 | `lock()` 创建顺序节点 + 前驱 watch + park；`unLock()` 删除当前节点 |
| `ZookeeperConfig` | Config | `ZooKeeper` Client Bean 创建 + 连接配置 |
| `JsonTool` | 工具 | ZK 节点值 JSON 序列化（记录 clientId / 创建时间） |
| `AppApplicationController` | Controller | HTTP 接口演示 |

### 3.2 Maven 依赖

| 依赖 | scope | 用途 |
|------|-------|------|
| `org.apache.zookeeper:zookeeper` | compile | 原生 Java 客户端 |
| `hutool-all` | compile | 工具辅助 |
| `gson` | compile | JSON 序列化 |

### 3.3 中间件拓扑

```
临时单实例 Zookeeper 3.9.5

端口: 临时栈 2182 / 准生产 2181
锁路径: /distributed_lock/{lockKey}/
       ├── seq-000001（持锁者）
       ├── seq-000002（等待者 1，监听 seq-000001）
       └── seq-000003（等待者 2，监听 seq-000002）
```

阻塞语义：每个新创建的顺序节点只监听自己的**前一个**节点。前驱节点被删除（unlock）→ watcher 触发 → `unpark` 当前线程 → 检查自己是不是最小序号 → 是的话持锁。这个模式避免了每个等待者都 watch 同一个节点（惊群效应）。

---

## 4. 实验设计

### 4.1 集成测试设计

| IntegrationTCase | 验证链路 | 中间件 |
|------------------|----------|--------|
| `SpringBootDistributedLockZookeeperIntegrationTCase` | HTTP → `DistributedLockZookeeperTool` → ZK | ZK 3.9 |

### 4.2 run-integration.sh SOP

```bash
cd test-env/scripts
./run-integration.sh --module SpringBoot-Distributed-Lock-Zookeeper
```

所需 profile：`zookeeper`

---

## 5. 实验结果

### 5.1 通过情况

| 指标 | 结果 |
|------|------|
| IntegrationTCase 通过 | 1 / 1 ✅ |
| 中间件健康检查 | Socket → ZK 2182 |

---

## 6. 结论

### 6.1 可行性判定

✅ **可行，但生产环境请用 Curator**。原生 ZK API 能跑，但 Curator 在重连、连接管理、锁续期等边界条件上更成熟。

### 6.2 生产落地建议

- **必须用 Curator 或其他成熟客户端**：原生 ZK 重连时会丢失临时节点（session expired），Curator 有 ConnectionStateListener 处理重连
- **临时节点的 session 过期不等于你的锁就安全释放了**：ZK 选举期间可能出现 session 重连时间被重置的边界
- **大集群场景注意 watch 风暴**：虽然前驱监听避免了惊群，但海量客户端抢锁时 ZK 服务端负载仍不容忽视
- **必须定期 `close()` ZooKeeper 对象**：连接泄漏 = 临时节点永不删除 = 锁幽灵

### 6.3 与同场景方案的 Trade-off

| 维度 | 本方案 (ZK 原生) | ZK Curator | MySQL | Redis SETNX |
|------|-----------------|------------|-------|-------------|
| 强一致 | ✅ ZAB | ✅ ZAB | ✅ ACID | ❌ 主从丢锁 |
| FIFO 公平 | ✅ 顺序节点 | ✅ 同 | ❌ | ❌ |
| 自动释放 | ✅ 临时节点 | ✅ 同 | ⚠️ 依赖连接池 | ✅ TTL |
| 自动续期 | ❌ 无 | ✅ 有 | ❌ 无 | ❌ 需自实现 |
| 生产成熟度 | ⚠️ 需自己兜底 | ✅ | ⚠️ | ⚠️ |
| 代码复杂度 | 高（学习价值） | 低 | 低 | 中 |

---

## 7. 参考资料

- [Zookeeper 官方 Wiki: Recipes - Locks](https://zookeeper.apache.org/doc/r3.9.0/recipes.html#sc_recipes_Locks) — ZK 锁的标准实现，本模块的原型
- [Curator Framework: DistributedLock](https://curator.apache.org/curator-recipes/distributed-lock.html) — Curator 的成熟封装

---

> 🧠 **学习价值**：Curator 模块是"生产版 ZK 锁"，本模块是"手写版 ZK 锁"。对比阅读两个模块的代码，可以理解 Curator 封装掉了哪些边界条件。
