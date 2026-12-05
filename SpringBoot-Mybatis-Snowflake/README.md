# SpringBoot-Mybatis-Snowflake

## 说明
将雪花算法（Snowflake ID）与 MyBatis 拦截器结合，实现实体主键和审计字段的自动填充。自定义 `SnowflakeTool`（单例模式，支持 workerId/datacenterId 配置）生成分布式全局唯一 ID；`MybatisInterceptor` 拦截 `Executor.update()`，INSERT 时自动为 BaseEntity 填充雪花 ID、isEnable、createTime、updateTime，UPDATE 时自动更新 updateTime。演示了 MyBatis 插件 + 全局主键生成器的典型用法。

## 核心类
| 类名 | 职责 |
|------|------|
| SnowflakeTool | 雪花算法实现，64 位 ID（时间戳 + 数据中心 + 机器标识 + 序列号） |
| MybatisInterceptor | 拦截 Executor.update()，自动填充 BaseEntity 的 id/isEnable/createTime/updateTime |
| BaseEntity | 公共实体基类，含 id / isEnable / createTime / updateTime 字段 |
| MybatisConfig | 注册拦截器到 MyBatis-Plus 配置 |
| AccountDao + Account | 示例 Mapper 和实体 |

## 依赖中间件
- MySQL（Docker-Compose-Mysql），端口 3306，库名 `docker_mybatis_snowflake`

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Mysql && docker compose up -d
# 运行集成测试（使用 H2 内存库 + schema.sql）
mvn test
# 启动应用（端口 9002，context-path /mybatis）
mvn spring-boot:run
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/spring/mybatis/snowflake/
- 雪花工具: src/main/java/cn/z201/example/spring/mybatis/snowflake/config/SnowflakeTool.java
- 拦截器: src/main/java/cn/z201/example/spring/mybatis/snowflake/config/MybatisInterceptor.java
- 配置: src/main/resources/application-dev.yml
- 测试: src/test/resources/db/schema.sql + AppApplicationIntegrationTCase.java
