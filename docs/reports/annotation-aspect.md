# 共享注解切面技术组件调研报告

> **文档类型**：场景报告 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Aop-Log · SpringBoot-Mybatis-Audit
> **SOP 配套**：`test-env/scripts/run-integration.sh --module <模块名>`
> **可复现性**：✅

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| AOP | Aspect Oriented Programming | Spring AOP 切面编程 |
| JoinPoint | 连接点 | 切面可拦截的方法执行点 |
| PlugI | Plugin Interface | SpringBoot-* 模块自定义的切面扩展接口 |
| Processor | 处理器 | Mybatis-Audit 的责任链路处理器 |

---

## 二、执行摘要

### 2.1 一句话结论

两个模块共享了**完全同名**的 `MonitorAnnotation` + `MonitorAnnotationAspectPlugI` 体系，但**属性定义和业务实现完全不同**——Aop-Log 是"接口调用日志切面"，Mybatis-Audit 是在这套基础上扩展出来的"审计事件落盘系统"。

### 2.2 关键洞察

1. **两个模块各自独立定义了一套同名注解和接口**，不是继承或 import 关系，是各自拷贝修改后演化
2. **Mybatis-Audit 有三层机制**：AOP 注解切面 → Processor 责任链 → 独立 MybatisInterceptor（三层独立但互补）
3. **Aop-Log 的 PlugImpl 只有日志/扩展点调用**；Mybatis-Audit 的 PlugImpl 会把审计事件落盘到 `BizAuditLogDao`

---

## 三、背景与动机

### 3.1 命题定义

如何用 Spring AOP + 自定义注解实现业务方法的**横切关注点**——接口调用监控、审计日志、性能统计等。

### 3.2 涉及的模块

| 模块 | 切面目标 | 注解属性 | PlugImpl 业务 | Processor 链路 |
|------|----------|----------|---------------|----------------|
| Aop-Log | HTTP Controller 方法 | `title` `showRequestData` `showResponseData` `auth` `alarm` `timeout` | 记录请求/响应参数、耗时 | ❌ 无 |
| Mybatis-Audit | 任意 Spring Bean 方法 | `audit` `type` `title` `descriptionExpression` | 调 `AuditServiceI` 落盘 | ✅ 有（`execute()` 责任链） |

---

## 四、候选方案横向对比

### 4.1 MonitorAnnotation 对比

| 属性 | Aop-Log | Mybatis-Audit | 说明 |
|------|---------|---------------|------|
| `title` | ✅ 接口名 | ✅ 审计事件名 | 语义相同 |
| `showRequestData` | ✅ | ❌ | Aop-Log 专属 |
| `showResponseData` | ✅ | ❌ | Aop-Log 专属 |
| `auth` | ✅ | ❌ | Aop-Log 专属 |
| `alarm` | ✅ | ❌ | Aop-Log 专属 |
| `timeout` | ✅ | ❌ | Aop-Log 专属 |
| `audit` | ❌ | ✅ | Mybatis-Audit 专属 |
| `type` | ❌ | ✅ | Mybatis-Audit 专属 |
| `descriptionExpression` | ❌ | ✅ | Mybatis-Audit 专属 |

**结论**：两个注解 `@Target(METHOD)` + `@Retention(RUNTIME)` 目标一致，但属性集合 0 交集（除了 `title`）。说明演化方向完全分化。

### 4.2 切面实现对比

| 维度 | Aop-Log | Mybatis-Audit |
|------|---------|---------------|
| Aspect 类 | `MonitorAnnotationAspect` | `MonitorAnnotationAspect`（同名） |
| AOP 注解 | `@Aspect` `@Around` | `@Aspect` `@Around` |
| 拦截范围 | 带 `@MonitorAnnotation` 的 Spring Bean 方法 | `cn.z201..*` 包下带注解的方法 |
| 实际业务 | 1. 记录 HTTP URL + 请求/响应参数 2. 调用 PlugI 的 `authentication(before/after)` 扩展点 | 直接委托给 `PlugI.around(joinPoint)` |

### 4.3 PlugI + PlugImpl 对比

| 维度 | Aop-Log | Mybatis-Audit |
|------|---------|---------------|
| 接口方法 | `authentication()` `before()` `after()` | 委托给 `around()` |
| PlugImpl 业务 | 日志输出 + 扩展点调用 | `auditRepository.add(annotation, args)` → 落盘 |
| Processor 责任链 | ❌ 无 | ✅ `execute()` → `before()` → 下一个 Processor |

### 4.4 Mybatis-Audit 独有机制

Mybatis-Audit 除了 AOP 体系，还有两套独立机制：

| 组件 | 类型 | 与 AOP 体系的关系 |
|------|------|-------------------|
| `MybatisInterceptor implements Interceptor` | MyBatis 拦截器 | 独立：拦截 `Executor.update`，给 INSERT/UPDATE 设置主键、创建时间、更新时间 |
| `AuditServiceI` / `AuditServiceImpl` | Service | 被 PlugImpl 调用，负责审计事件落盘 |

调用关系：

```
@MonitorAnnotation 方法
    ↓
MonitorAnnotationAspect (AOP @Around)
    ↓
MonitorAnnotationAspectPlugI.around(joinPoint)
    ↓
MonitorAnnotationAspectPlugImpl
    ↓
AuditServiceI.add()
    ↓
BizAuditLogDao (MyBatis Plus BaseMapper)
    ↓
MySQL（独立 MybatisInterceptor 同时在干主键/时间注入）
```

---

## 五、实验设计

### 5.1 可复现性检查清单

- [ ] Aop-Log：`./test-env/scripts/run-integration.sh --module SpringBoot-Aop-Log`
- [ ] Mybatis-Audit：`./test-env/scripts/run-integration.sh --module SpringBoot-Mybatis-Audit`（profile `mysql`）

---

## 六、生产边界条件分析

| 问题 | 模块 | 影响 | 修法 |
|------|------|------|------|
| 拦截性能 | 两者 | AOP 代理有 ~20ns 开销 | 合理的 pointcut 范围 |
| PlugImpl 业务过重 | Mybatis-Audit | 审计落盘阻塞主线程 | 异步执行 + 本地缓存 |
| MybatisInterceptor 与 AOP 职责重叠 | Mybatis-Audit | 同一个业务对象同时经过 AOP + 拦截器 | 明确分层：AOP 业务审计，拦截器数据层补充 |

---

## 七、选型矩阵

### 7.1 按业务场景推荐

| 场景 | 方案 |
|------|------|
| 接口调用监控（请求/响应/耗时） | Aop-Log 风格 ✅ |
| 审计事件落盘 | Mybatis-Audit 风格 ✅ |
| 数据层自动填充（主键/时间/创建人） | MybatisInterceptor（与 AOP 解耦） |

### 7.2 Trade-off

| 维度 | Aop-Log | Mybatis-Audit |
|------|---------|---------------|
| 复杂度 | 低 | 高（三层机制） |
| 职责范围 | 日志/监控 | 审计/落盘 |
| 依赖中间件 | 无 | MySQL |
| Processor 责任链 | ❌ | ✅ |

---

## 八、参考资料

- [Spring 官方 AOP 文档](https://docs.spring.io/spring-framework/docs/current/reference/html/core.html#aop)
- [MyBatis Interceptor 机制](https://mybatis.org/mybatis-3/plugin.html)

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿 |
