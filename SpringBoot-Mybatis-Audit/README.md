# SpringBoot-Mybatis-Audit

## 说明
基于 Spring AOP 自定义 `@MonitorAnnotation` 审计注解，拦截 Controller 层带注解的方法，自动记录操作类型、标题、描述，并写入 `biz_audit_log` 表。注解支持 SpEL 风格的参数表达式（如 `#{[0].id}`）从方法入参中提取动态内容作为审计描述。配合 MDC 链路追踪工具和 MyBatis SnowflakeTool 主键生成，构成完整的「操作日志 → DB 落库」审计链路。

## 核心类
| 类名 | 职责 |
|------|------|
| MonitorAnnotation | 自定义审计注解，支持 audit/type/title/descriptionExpression 属性 |
| MonitorAnnotationAspect | AOP 切面，拦截 @MonitorAnnotation 注解的方法，委托给 PlugI 实现 |
| AuditRepository | 审计日志持久化，通过 BizAuditLogDao 写入 biz_audit_log 表 |
| AuditServiceImpl | 业务层示例，演示如何调用 Repository 写入审计记录 |

## 依赖中间件
- MySQL（Docker-Compose-Mysql），端口 3306，库名 `docker_mybatis_audit`

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Mysql && docker compose up -d
# 运行单元测试
mvn test
# 启动应用（端口 9041）
mvn spring-boot:run
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/spring/mybatis/audit/
- AOP: src/main/java/cn/z201/example/spring/mybatis/audit/config/aspect/
- 持久化: src/main/java/cn/z201/example/spring/mybatis/audit/persistence/
- 配置: src/main/resources/application-dev.yml
- 测试: src/test/java/cn/z201/example/spring/mybatis/audit/AppApplicationTest.java
