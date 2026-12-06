# 异步线程池 MDC 日志上下文传播调研报告

> **文档类型**：单模块调研 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Mdc-Log
> **SOP 配套**：`test-env/scripts/run-integration.sh --module SpringBoot-Mdc-Log`
> **可复现性**：✅

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| MDC | Mapped Diagnostic Context | SLF4J/Logback 线程本地键值对，日志自动打印 traceId |
| ThreadLocal | 线程本地变量 | MDC 底层存储 |
| OncePerRequestFilter | Spring 过滤器基类 | 每个 HTTP 请求只执行一次 |
| @Async | Spring 异步注解 | 方法在不同线程池中异步执行 |

---

## 二、执行摘要

### 2.1 一句话结论

MDC 是**线程本地**存储，异步线程池执行时 MDC 上下文会丢失。本模块通过 `MdcThreadPoolTaskExecutor extends ThreadPoolTaskExecutor` 重写 `submit/execute`，把提交线程的 MDC 上下文传递给异步执行线程。

### 2.2 关键洞察

1. **普通 ThreadPoolTaskExecutor 不会自动传递 MDC**——异步方法里的日志 traceId 是空的
2. **本模块用 InheritableThreadLocal 不是方案**——线程池复用线程时 InheritableThreadLocal 也不传递
3. **正确做法**：重写 `before/after` 钩子，在提交前 `getCopyOfContextMap()`、执行前 `setContextMap()`、执行后 `clear()`

---

## 三、核心机制

### 3.1 组件清单

| 组件 | 类型 | 职责 |
|------|------|------|
| `MdcTraceContextFilter` | Filter | HTTP 请求入口，`OncePerRequestFilter`，给 MDC 放 traceId + requestId |
| `MdcThreadPoolTaskExecutor` | Executor | `extends ThreadPoolTaskExecutor`，重写提交方法传递 MDC |
| `MdcTool` | 工具 | ThreadLocal 包装，put/get/remove traceId |
| `MdcThreadTaskUtils` | Utils | 封装 getCopyOfContextMap |
| `AppApplicationController` | Controller | `@Async` 方法演示 |
| `AppApplication` | Main | `@EnableAsync` 启用异步 |

### 3.2 调用链路

```
HTTP 请求进来
  → MdcTraceContextFilter.doFilter(): put MDC(traceId=xxx)
  → Controller 同步方法（MDC traceId 自动打印到日志）
  → Controller 调 @Async Service 方法
     ↓
     普通 ThreadPoolTaskExecutor ❌ → 异步线程 MDC 丢失
     MdcThreadPoolTaskExecutor ✅ → 提交时 getCopyOfContextMap →
                                   execute 前 setContextMap →
                                   业务方法执行（日志 traceId 完整）→
                                   execute 后 clear
```

### 3.3 Maven 依赖

只有 SpringBoot starter，无额外中间件依赖。**L2 单元测试可跑，L3 需要看 `@Async` 是否正确配置**。

---

## 四、生产边界条件分析

| 问题 | 影响 | 修法 |
|------|------|------|
| Filter 里的 traceId 生成 | 每次请求唯一，跨链路传播 | 建议从上游 Header 取，生成 UUID |
| 线程池资源释放 | 执行后必须 `MDC.clear()`，否则线程复用时残留 | afterExecute 钩子清理 |
| @Config + @Bean 注册方式 | MdcThreadPoolTaskExecutor 必须作为 Bean 注册 | `@EnableAsync + @Bean` |
| 多线程池场景 | 每个线程池都要传 MDC 吗？ | 是的，封装成通用 MdcExecutor 替换所有 ThreadPoolTaskExecutor |

---

## 五、选型矩阵

| 方案 | 传递方式 | 适用场景 |
|------|----------|----------|
| InheritableThreadLocal | JDK 自动继承子线程 | ❌ 线程池复用时不继承 |
| 重写 ThreadPoolTaskExecutor ✅ | submit/execute 时显式复制 MDC | 本模块方案，生产可用 |
| 拦截器/切面传递 AOP | 自动包装所有 @Async | 比手动改线程池更通用但性能略差 |
| Logback MDC Insert | Logback 配置 | ❌ 不解决传递问题 |

---

## 六、参考资料

- [Logback MDC 官方文档](https://logback.qos.ch/manual/mdc.html)
- [Spring 官方: @Async + MDC 传递](https://docs.spring.io/spring-framework/docs/current/javadoc-api/org/springframework/scheduling/annotation/Async.html)

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿 |
