# Spring 核心并发特性调研报告

> **文档类型**：场景报告 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Blocking-Queue · SpringBoot-Scheduling-Tasks
> **SOP 配套**：无需中间件
> **可复现性**：✅ L1 Mock 可跑

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| @Scheduled | Spring 定时任务注解 | 替代 @EnableScheduling 后 cron/fixedDelay/fixedRate 触发 |
| BlockingQueue | JDK 阻塞队列接口 | ArrayBlockingQueue / LinkedBlockingQueue / PriorityBlockingQueue |
| Cron 表达式 | 定时触发语法 | 7 段或 6 段 |

---

## 二、执行摘要

### 2.1 一句话结论

两个模块演示 Spring 核心并发特性的两个正交方向：**Blocking-Queue 用 `CommandLineRunner` 演示三种阻塞队列的生产/消费模型**；**Scheduling-Tasks 用 `@Scheduled` 演示 cron/fixedDelay/fixedRate 三种定时触发模式**。

### 2.2 关键洞察

1. **Blocking-Queue 三种实现**的核心差异：Array 是有界固定容量、Linked 是可选有界默认无界、Priority 按优先级而非 FIFO
2. **@Scheduled 默认单线程池**——多个定时任务串行执行，某个任务执行时间长会拖慢其他任务
3. 两个模块**都不需要外部中间件**——纯 SpringBoot + JDK 就能演示

---

## 三、候选方案横向对比

### 3.1 SpringBoot-Blocking-Queue

**核心原理**：`CommandLineRunner` 启动后同时启动生产者和消费者线程，生产者往队列放元素，消费者从队列 `take()` 取出。

**三种队列**：

| 队列 | 类型 | 容量 | 排序 | 核心类 |
|------|------|------|------|--------|
| ArrayBlockingQueue | 有界固定 | 构造时指定 | FIFO | `ArrayBlockingQueueManager` |
| LinkedBlockingQueue | 可选有界 | 默认无界 | FIFO | `LinkedBlockingQueueManager` |
| PriorityBlockingQueue | 无界 | 无界 | 元素 Comparator | `PriorityBlockingQueueManager` |

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `AppCommandLineRunner` | Runner | 启动生产者+消费者线程 |
| `XxxBlockingQueueManager` | Manager | 每种队列的 produce/consume 封装 |
| `BlockingDto` | DTO | 队列元素载体 |

**Maven 依赖**：`spring-boot-starter-webflux`（CommandLineRunner 在 Webflux 场景用）· `wildfly-client-config` · `hutool-core`

### 3.2 SpringBoot-Scheduling-Tasks

**核心原理**：`@EnableScheduling` 启用定时任务，`ScheduleTasks` 类里的 `@Scheduled` 方法自动触发。

**触发模式**：

| 模式 | 示例 | 语义 |
|------|------|------|
| `cron` | `@Scheduled(cron = "0/5 * * * * ?")` |  cron 表达式，灵活但复杂 |
| `fixedDelay` | `@Scheduled(fixedDelay = 1000)` | 上次执行完成后等 1s 再触发 |
| `fixedRate` | `@Scheduled(fixedRate = 1000)` | 严格按 1s 间隔，不管上次执行多久 |

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `ScheduleTasks` | Task | 3 种触发模式的演示方法 |
| `AppApplication` | Main | `@EnableScheduling` + `@SpringBootApplication` |

**Maven 依赖**：只有 `spring-boot-starter` + `spring-boot-starter-undertow`。**零外部依赖**。

---

## 四、生产边界条件分析

| 问题 | 模块 | 影响 | 修法 |
|------|------|------|------|
| 定时任务单线程池 | Scheduling-Tasks | 任务间互相阻塞 | 配置 `@Bean ThreadPoolTaskScheduler` 多线程 |
| 队列容量无界 OOM | LinkedBlockingQueue | 默认无界，生产风险 | 显式设置容量 |
| PriorityBlockingQueue 元素比较器 | Scheduling-Tasks | 元素必须实现 Comparable | 自定义 Comparator 构造 |
| Cron zone 时区 | Scheduling-Tasks | 默认服务器时区，可能错 | `@Scheduled(cron = "..." zone = "Asia/Shanghai")` |

---

## 五、参考资料

- [Spring 官方: @Scheduled](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/scheduling/annotation/Scheduled.html)
- [JDK: BlockingQueue](https://docs.oracle.com/en/java/javase/17/docs/api/java.base/java/util/concurrent/BlockingQueue.html)

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿 |
