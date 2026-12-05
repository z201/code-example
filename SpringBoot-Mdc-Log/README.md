# SpringBoot-Mdc-Log

## 说明
基于 SLF4J MDC（Mapped Diagnostic Context）实现全链路日志追踪。通过 MdcTraceContextFilter 从 HTTP Header 提取/生成 traceId 放入 MDC，通过重写的 MdcThreadPoolTaskExecutor 在线程池任务执行前自动传递父线程 MDC 上下文，实现异步场景下 traceId 不丢失。

## 核心类
| 类名 | 职责 |
|------|------|
| MdcTraceContextFilter | OncePerRequestFilter，从请求头注入 traceId 到 MDC |
| MdcThreadPoolTaskExecutor | 继承 ThreadPoolTaskExecutor，Runnable/Callable 执行前自动传播 MDC |
| MdcTool | TraceId 生成工具 |
| MdcApiConstant | MDC Key 常量定义 |
| MdcThreadTaskUtils | 线程任务工具类 |
| AppApplicationController | 示例 Controller |

## 依赖中间件
- 无

## 快速运行
```bash
mvn spring-boot:run -Pdev
# 观察日志输出中的 traceId（logback-spring.xml 中配置了 %X{traceId}）
# 运行测试
mvn test -Dtest=AppApplicationTest -Pdev
```

## 关键代码路径
- Filter: src/main/java/.../MdcTraceContextFilter.java
- 线程池: src/main/java/.../MdcThreadPoolTaskExecutor.java
- 日志配置: src/main/resources/logback-spring.xml
