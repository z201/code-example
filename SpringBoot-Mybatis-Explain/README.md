# SpringBoot-Mybatis-Explain

## 说明
通过自定义 MyBatis Interceptor 拦截 `Executor.query()` 方法，对所有 SELECT 类型的 SQL 自动追加 `EXPLAIN` 前缀执行，将 MySQL 执行计划（type / possible_keys / key / key_len / rows / Extra 等字段）格式化输出到日志，同时记录原始 SQL 和总耗时。演示了 MyBatis 插件机制如何在不改业务代码的前提下做 SQL 审计和慢查询诊断。

## 核心类
| 类名 | 职责 |
|------|------|
| MybatisInterceptor | MyBatis 拦截器，对 SELECT 语句自动执行 EXPLAIN 并输出执行计划 |
| ExplainResultDto | EXPLAIN 结果字段的 DTO 映射（id/select_type/table/type/key 等） |
| MybatisConfig | 注册拦截器到 MyBatis-Plus 配置 |
| AccountDao + Account | 示例 Mapper 和实体，配合 Controller 触发查询 |

## 依赖中间件
- MySQL（Docker-Compose-Mysql），端口 3306，库名 `docker_mybatis_explain`

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Mysql && docker compose up -d
# 运行集成测试（使用 H2 内存库 + schema.sql）
mvn test
# 启动应用（端口 9023，context-path /mybatis）
mvn spring-boot:run
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/spring/mybatis/explain/
- 拦截器: src/main/java/cn/z201/example/spring/mybatis/explain/config/MybatisInterceptor.java
- 配置: src/main/resources/application-dev.yml
- 测试: src/test/resources/db/schema.sql + AppApplicationIntegrationTCase.java
