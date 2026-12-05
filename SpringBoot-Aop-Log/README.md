# SpringBoot-Aop-Log

## 说明
基于自定义 @MonitorAnnotation 注解实现的通用 AOP 日志切面，通过 @Around 拦截 Controller 方法，自动记录请求 IP、方法名、URL、请求参数、响应数据和执行耗时。支持通过 MonitorAnnotationAspectPlugI 接口扩展认证、前置和后置处理逻辑。

## 核心类
| 类名 | 职责 |
|------|------|
| MonitorAnnotationAspect | @Around 切面核心，拦截执行并打印 debug 日志 |
| MonitorAnnotation | 自定义注解（title/showRequestData/showResponseData/timeout） |
| MonitorAnnotationAspectPlugI | 插件接口（authentication/before/after） |
| IndexController | 示例 Controller |
| AppApplication | 启动类 |

## 依赖中间件
- 无

## 快速运行
```bash
mvn spring-boot:run -Pdev
# 端口 9031
# curl http://localhost:9031/ — 观察 debug 日志中的请求/响应/耗时
# 运行测试
mvn test -Dtest=AopLogTest -Pdev
```

## 关键代码路径
- 切面: src/main/java/.../aspect/MonitorAnnotationAspect.java
- 注解: src/main/java/.../aspect/annotation/MonitorAnnotation.java
- 端口: 9031
