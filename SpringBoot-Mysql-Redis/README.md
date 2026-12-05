# SpringBoot-Mysql-Redis

## 说明
Spring Boot 同时连接 MySQL 和 Redis 的最小演示项目。通过 JdbcTemplate 查询 SHOW DATABASES，通过 RedisTemplate 获取 Redis 服务信息（版本、内存使用等），在同一个 Controller 中返回两种中间件的连接状态，验证 Docker Compose 环境中双中间件的连通性。

## 核心类
| 类名 | 职责 |
|------|------|
| AppApplicationController | REST 入口，index() 返回 MySQL + Redis 信息 |
| RedisConfig | RedisTemplate 序列化配置 |
| AppApplication | 启动类 |

## 依赖中间件
- Redis（Docker-Compose-Redis）
- MySQL（Docker-Compose-Mysql）

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Mysql && docker compose up -d
cd ../Docker-Compose-Redis && docker compose up -d
# 启动应用（端口 9000，context-path: /docker）
mvn spring-boot:run -Pdev
# 访问 http://localhost:9000/docker/
```

## 关键代码路径
- Controller: src/main/java/.../docker/AppApplicationController.java
- 配置: src/main/resources/application.yml
- 端口: 9000
