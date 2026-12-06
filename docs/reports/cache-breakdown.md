# 缓存击穿/穿透/雪崩防护技术组件调研报告

> **文档类型**：单模块调研 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Redis-Cache-Breakdown
> **SOP 配套**：`test-env/scripts/run-integration.sh --module SpringBoot-Redis-Cache-Breakdown`
> **可复现性**：✅

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| 缓存击穿 | Hot Key 过期瞬间大量并发请求同时打到 DB | 本模块防护对象之一 |
| 缓存穿透 | 请求不存在的 key，Redis miss + DB 也不存在，每次都穿透到 DB | 防护对象 |
| 缓存雪崩 | 大量 key 在同一时间过期，DB 瞬时压力飙升 | 防护对象 |
| 空值缓存 | 给不存在的 key 缓存 `""` / 特定空值 | 防穿透 |
| 互斥锁 | 同一 key 同时只有一个请求查 DB | 防击穿 |

---

## 二、执行摘要

### 2.1 一句话结论

三阶段防护：**查缓存 → 未命中时加互斥锁 → 查 DB 并写回缓存（不存在则写空值 + 短期 TTL）**。核心在互斥锁环节——用 Redis `setIfAbsent` + Lua 解锁。

### 2.2 关键洞察

1. **互斥锁只在缓存 miss 时生效**，正常命中路径零开销
2. **空值缓存的 TTL 必须远短于正常缓存**（如 60s vs 30min），防止脏数据
3. **锁要设置超时**：防止业务 crash 后锁不释放导致其他请求永远等

---

## 三、背景与动机

### 3.1 命题定义

缓存击穿/穿透/雪崩是高并发架构下的经典问题。单一防护手段不足以覆盖三种场景——需要组合拳。

### 3.2 涉及的模块

| 模块 | 核心类 | 依赖 |
|------|--------|------|
| Redis-Cache-Breakdown | `AppApplicationServiceImpl`（三阶段防护实现）| `spring-boot-starter-jdbc` + `spring-boot-starter-data-redis` + `mysql-connector-j` |

### 3.3 成功 / 失败标准

| 指标 | 目标 |
|------|------|
| 击穿防护 | Hot Key 过期时只有一个请求查 DB |
| 穿透防护 | 不存在的 key 不会每次都查 DB |
| 雪崩防护 | 同批量过期不会同时打 DB |

---

## 四、核心机制

### 4.1 三阶段防护流程

```
请求进来 → 1. 查 Redis 缓存
           ├── 命中 → 直接返回
           └── miss ↓
           2. 加互斥锁 Redis.setIfAbsent(lockKey, clientId, TTL)
              ├── 拿到锁 ↓
              │   3. 查 DB
              │   ├── 有数据 → 写 Redis + 返回
              │   └── 无数据 → 写 Redis 空值（短 TTL）+ 返回
              │   释放锁 Lua 脚本
              └── 没拿到锁 → 短暂 sleep 后重试（回到步骤 1）
```

### 4.2 组件清单

| 组件 | 类型 | 职责 |
|------|------|------|
| `AppApplicationServiceImpl` | Service | `getData(key)` 实现三阶段防护 |
| `AppApplicationController` | Controller | HTTP `/{id}` 接口 |
| `RedisConfig` | Config | Lettuce 连接池 |

### 4.3 Maven 依赖

| 依赖 | scope | 用途 |
|------|-------|------|
| `spring-boot-starter-jdbc` | compile | MySQL 连接 |
| `mysql-connector-j` | compile | MySQL Driver |
| `spring-boot-starter-data-redis` | compile | Redis + Lettuce |
| `commons-pool2` | compile | Lettuce 连接池 |

### 4.4 中间件

| 组件 | 版本 | 用途 |
|------|------|------|
| MySQL 8.0.23 | 持久化存储 | lock table / 实际业务表 |
| Redis 6.2.17 | 缓存层 | 业务缓存 key + 互斥锁 key |

---

## 五、实验设计

### 5.1 可复现性检查清单

- [ ] `./test-env/scripts/run-integration.sh --module SpringBoot-Redis-Cache-Breakdown`（profile `mysql redis`）
- [ ] 预期：IntegrationTCase 通过，三阶段防护链路正常

---

## 六、生产边界条件分析

| 问题 | 影响 | 修法 |
|------|------|------|
| Redis 宕机 | 缓存全失效，流量全部打 DB | DB 连接池限流 + 降级返回 |
| Lua 解锁脚本 crash | 锁到 TTL 才释放 | 锁 TTL 必须足够短（10-30s） |
| 空值缓存被污染 | 恶意请求大量不存在的 key → Redis 被空值占满 | 空值 key 加前缀 + 独立内存监控 |
| 锁粒度太粗 | 全局锁 vs key 级锁 → 影响并发 | key 级锁（本模块正确实现） |

---

## 七、选型矩阵

| 场景 | 核心防护 |
|------|----------|
| 电商商品详情页（热点 key） | 互斥锁防击穿 + 过期时间随机偏移防爆雪崩 |
| 用户 ID 查询（穿透重灾区） | 空值缓存防穿透 |
| 综合查询 | 三阶段组合拳 ✅ |

---

## 八、参考资料

- [美团技术团队: 缓存击穿的三种方案](https://tech.meituan.com/2018/03/15/cache-penetration-causes-and-solutions.html)
- [Redis 官方: SET with NX + EX/PX](https://redis.io/docs/latest/commands/set/)

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿 |
