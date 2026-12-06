# 预可研文档

> 本目录是项目 SOP 的**最终产出层**：每个 SpringBoot 技术场景 = 一份调研报告。
> 报告颗粒度基于**代码真实技术命题**（非模块名关键词），同命题多模块自动合并横向对比。

---

## 目录结构

```
docs/
├── README.md                    本文件（入口索引）
├── spec/                        规范层 — "怎么写"
│   ├── SPEC.md                  文档规范本身
│   └── TEMPLATE.md              调研文档模板
└── reports/                     产出层 — "写了什么"（11 份，覆盖全部 26 个模块）
    ├── distributed-lock.md       分布式锁 4 方案横向对比
    ├── redis-distributed-lock.md Redis 锁：手写 SETNX+Lua vs Redisson
    ├── delayed-queue.md          延迟队列：内存 DelayQueue vs Redis ZSet
    ├── spring-concurrency.md     Spring 并发：阻塞队列 + 定时任务
    ├── annotation-aspect.md      共享注解切面：Aop-Log vs Mybatis-Audit
    ├── mybatis-interceptor.md    MyBatisInterceptor 3 模块 + JDBC 扩展 2 模块
    ├── redis-data-structures.md  Redis 高级数据结构：Bloom/Geo/Scan
    ├── cache-breakdown.md        缓存击穿/穿透/雪崩三阶段防护
    ├── mdc-trace.md              异步线程池 MDC 上下文传播
    ├── webclient-email-jmh.md    响应式 HTTP + 邮件模板 + JMH 基准测试
    └── test-mock-mysql-redis.md  Mock 测试 + MySQL/Redis 双存储联合
```

---

## 报告索引（按技术域分组）

### 分布式锁（同命题多方案横向对比价值最高）

| 报告 | 核心命题 | 覆盖模块 | 状态 |
|------|----------|----------|------|
| [distributed-lock.md](https://github.com/z201/code-example/blob/main/docs/reports/distributed-lock.md) | 分布式互斥锁 4 种技术方案对比 | Distributed-Lock-Mysql / Redis / Zookeeper / Curator | ✅ |
| [redis-distributed-lock.md](https://github.com/z201/code-example/blob/main/docs/reports/redis-distributed-lock.md) | Redis 锁：手写 SETNX+Lua vs 成熟 Redisson 客户端 | Distributed-Lock-Redis / Redisson | ✅ |

### 队列与并发

| 报告 | 核心命题 | 覆盖模块 | 状态 |
|------|----------|----------|------|
| [delayed-queue.md](https://github.com/z201/code-example/blob/main/docs/reports/delayed-queue.md) | 延迟队列：Webflux 内存 DelayQueue vs Redis ZSet 扫描 | Delayed-Message-Queue / Redis-Delayed-Queue | ✅ |
| [spring-concurrency.md](https://github.com/z201/code-example/blob/main/docs/reports/spring-concurrency.md) | Spring 核心并发：三种阻塞队列 + 三种定时触发 | Blocking-Queue / Scheduling-Tasks | ✅ |

### AOP 与拦截器

| 报告 | 核心命题 | 覆盖模块 | 状态 |
|------|----------|----------|------|
| [annotation-aspect.md](https://github.com/z201/code-example/blob/main/docs/reports/annotation-aspect.md) | 共享 @MonitorAnnotation：基础日志切面 vs 完整审计 | Aop-Log / Mybatis-Audit | ✅ |
| [mybatis-interceptor.md](https://github.com/z201/code-example/blob/main/docs/reports/mybatis-interceptor.md) | MyBatisInterceptor 扩展点 3 种用法 + JDBC 层扩展（Batch + 动态数据源） | Mybatis-Audit / Mybatis-Explain / Mybatis-Snowflake / Mybatis-Batch / Dynamic-Data-Source | ✅ |

### Redis 数据结构高级应用

| 报告 | 核心命题 | 覆盖模块 | 状态 |
|------|----------|----------|------|
| [redis-data-structures.md](https://github.com/z201/code-example/blob/main/docs/reports/redis-data-structures.md) | BloomFilter（SETBIT 自实现）/ Geo / SCAN 增量迭代 | Redis-Bloom / Redis-Geo / Redis-Scan | ✅ |
| [cache-breakdown.md](https://github.com/z201/code-example/blob/main/docs/reports/cache-breakdown.md) | 缓存击穿/穿透/雪崩三阶段防护 | Redis-Cache-Breakdown | ✅ |

### 日志与链路

| 报告 | 核心命题 | 覆盖模块 | 状态 |
|------|----------|----------|------|
| [mdc-trace.md](https://github.com/z201/code-example/blob/main/docs/reports/mdc-trace.md) | 异步线程池 MDC 日志上下文传播 | Mdc-Log | ✅ |

### 其他（无中间件依赖 + 混合）

| 报告 | 核心命题 | 覆盖模块 | 状态 |
|------|----------|----------|------|
| [webclient-email-jmh.md](https://github.com/z201/code-example/blob/main/docs/reports/webclient-email-jmh.md) | Lucene 中文检索 + 响应式 HTTP + 邮件模板 + JMH 基准测试 | Lucene / WebClient / Email / JMH | ✅ |
| [test-mock-mysql-redis.md](https://github.com/z201/code-example/blob/main/docs/reports/test-mock-mysql-redis.md) | Mock 测试范例 + MySQL + Redis 双存储联合场景 | Test-Mock / Mysql-Redis | ✅ |

---

## 颗粒度设计原则

| 原则 | 说明 |
|------|------|
| 一个报告 = 一个技术命题 | 同命题下的多个模块自动合并 |
| 报告 ≠ 模块名分组 | 必须深入代码看实际验证什么 |
| 横向对比优先 | 手写 vs 成熟客户端、同命题不同实现的模块必须合并 |
| 单模块也可一份 | 没有横向对比价值的独立命题单独成报告 |
| JDBC 扩展归入拦截器报告 | Batch 和 DynamicDS 与 MybatisInterceptor 是同一层的两种扩展机制 |

---

## 使用说明

- **写新报告**：从 [TEMPLATE.md](https://github.com/z201/code-example/blob/main/docs/spec/TEMPLATE.md) 复制 → 按 [SPEC.md §2](https://github.com/z201/code-example/blob/main/docs/spec/SPEC.md) 规范填充 → 放到 reports/ 下 → 回到本文件加一行
- **更新已有报告**：直接改 reports/ 下的文件，末尾变更记录追加一条
- **规范迭代**：改 spec/ 下的文件，所有 reports/ 下的报告按新规范调整
- **链接规则**：仓库内文件一律用 GitHub 绝对地址，见 [SPEC.md §2](https://github.com/z201/code-example/blob/main/docs/spec/SPEC.md)
