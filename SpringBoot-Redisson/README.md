# SpringBoot-Redisson

## 说明
本模块演示 Redisson Java 客户端与 Spring Boot 的集成。通过 `RedissonConnectionFactory` 将 Redisson 接入 Spring Data Redis 抽象，配置主从模式（1 主 2 从）连接多个 Redis 实例，为上层 RedisTemplate 提供高可用的连接工厂。

## 核心类
- `RedisConfig` — Redisson 主从配置 + RedissonConnectionFactory Bean
- `AppApplication` — Spring Boot 启动类

## 快速运行
```bash
# Docker Compose 起 Redis 主从
cd Docker-Compose-Redis && docker compose up -d
# 调整 RedisConfig 中 master/slave 地址
# 启动应用
cd SpringBoot-Redisson && mvn spring-boot:run
```

## 关键代码路径
- Config: `src/main/java/cn/z201/example/spring/redisson/RedisConfig.java`
- App: `src/main/java/cn/z201/example/spring/redisson/AppApplication.java`
