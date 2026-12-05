# 预可研文档索引

> docs/ 是项目 SOP 的**最终产出层**：26 个 SpringBoot 模块 = 26 个技术命题的最小 MVP 预可研。
> 每个模块一份调研文档，记录命题定义、方案对比、验证过程、可行性结论。
>
> 模板见 [TEMPLATE.md](file:///Users/zengqingfeng/opt/code-java-example/docs/TEMPLATE.md) — 复制一份，按下面的分组命名填充即可。

---

## 分布式锁场景

> 同一个命题（"如何实现分布式互斥锁"）的 4 种技术方案横向对比。
> 场景总览（含选型矩阵）见 [distributed-lock/README.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/README.md)。

| 模块 | 调研文档 | 中间件 |
|------|----------|--------|
| SpringBoot-Distributed-Lock-Mysql | ✅ [mysql.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/mysql.md) | MySQL |
| SpringBoot-Distributed-Lock-Redis | ✅ [redis.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/redis.md) | Redis |
| SpringBoot-Distributed-Lock-Zookeeper | ✅ [zookeeper.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/zookeeper.md) | Zookeeper |
| SpringBoot-Distributed-Lock-Zookeeper-Curator | ✅ [curator.md](file:///Users/zengqingfeng/opt/code-java-example/docs/distributed-lock/curator.md) | Zookeeper Curator |

---

## MyBatis 场景

> MyBatis Plus 下的 5 种增强用法（审计、批处理、执行计划、雪花 ID、动态数据源）。

| 模块 | 调研文档 | 中间件 |
|------|----------|--------|
| SpringBoot-Mybatis-Audit | 📝 TODO | MySQL |
| SpringBoot-Mybatis-Batch | 📝 TODO | MySQL |
| SpringBoot-Mybatis-Explain | 📝 TODO | MySQL |
| SpringBoot-Mybatis-Snowflake | 📝 TODO | MySQL |
| SpringBoot-Dynamic-Data-Source | 📝 TODO | MySQL + Redis |

---

## Redis 场景

> Redis 单组件的 6 种典型玩法。

| 模块 | 调研文档 | 中间件 |
|------|----------|--------|
| SpringBoot-Redis-Bloom | 📝 TODO | Redis |
| SpringBoot-Redis-Cache-Breakdown | 📝 TODO | MySQL + Redis |
| SpringBoot-Redis-Delayed-Queue | 📝 TODO | Redis |
| SpringBoot-Redis-Geo | 📝 TODO | Redis |
| SpringBoot-Redis-Scan | 📝 TODO | Redis |
| SpringBoot-Redisson | 📝 TODO | Redis |

---

## 无中间件场景

> 不依赖外部中间件，纯 SpringBoot 特性演示。

| 模块 | 调研文档 | 说明 |
|------|----------|------|
| SpringBoot-Aop-Log | 📝 TODO | AOP 日志切面 |
| SpringBoot-Blocking-Queue | 📝 TODO | 阻塞队列 |
| SpringBoot-Delayed-Message-Queue | 📝 TODO | 延迟消息 |
| SpringBoot-Email | 📝 TODO | 邮件发送 |
| SpringBoot-JMH | 📝 TODO | 基准测试 |
| SpringBoot-Lucene | 📝 TODO | 全文检索 |
| SpringBoot-Mdc-Log | 📝 TODO | 链路日志 |
| SpringBoot-Scheduling-Tasks | 📝 TODO | 定时任务 |
| SpringBoot-WebClient | 📝 TODO | 响应式客户端 |

---

## 混合场景

| 模块 | 调研文档 | 中间件 |
|------|----------|--------|
| SpringBoot-Mysql-Redis | 📝 TODO | MySQL + Redis |

---

## 测试支撑

| 模块 | 说明 |
|------|------|
| SpringBoot-Test-Mock | 单元测试 Mock 范例 + 门禁支撑层（不用单独调研文档，机制见 [TEMPLATE.md §4.2](file:///Users/zengqingfeng/opt/code-java-example/docs/TEMPLATE.md#42-集成测试设计)） |

---

## 使用说明

### 新增模块的调研文档

1. 从 [TEMPLATE.md](file:///Users/zengqingfeng/opt/code-java-example/docs/TEMPLATE.md) 复制一份
2. 放到对应场景目录（不存在则创建），命名 `{模块名}.md`（小写短横线）
3. 填完 §1、§2、§6、§7（标准块），§3-§5 按需
4. 回到本文件更新对应的调研文档状态为 ✅

### 已有模块的更新

- 方案调整 → 更新 §2.2 决策日志 + §6 结论
- 实验发现新问题 → 更新 §5.3 边界条件
- 结论变更 → 更新 §6.1 + §6.3 trade-off 对比

### 不要写什么

- 不要贴大段业务代码，组件名 + 职责即可（§3.1 有格式）
- 不要重复 README 的"怎么跑"，跑命令在 [.workspace/BASELINE.md §4](file:///Users/zengqingfeng/opt/code-java-example/.workspace/BASELINE.md#4-集成测试-sop) 统一管理
- 不要写历史 commit 记录，SOP 相关变更统一记在 [BASELINE.md §8 踩坑速查](file:///Users/zengqingfeng/opt/code-java-example/.workspace/BASELINE.md#8-踩坑速查)
