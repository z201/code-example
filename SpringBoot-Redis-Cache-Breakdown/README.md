# SpringBoot-Redis-Cache-Breakdown

## 说明
本模块演示 Redis 缓存击穿/穿透问题的解决方案。通过分布式锁（setIfAbsent + Lua 解锁）防止热点 key 过期时大量请求同时打到 DB，同时缓存空值防止不存在的 key 反复查询数据库，是典型的缓存治理实践。

## 核心类
- `AppApplicationServiceImpl` — 核心业务类，实现加锁查询 + 空值缓存逻辑
- `AppApplicationController` — REST 控制器，按 ID 查询缓存数据
- `RedisConfig` — RedisTemplate 序列化配置
- `AppApplication` — Spring Boot 启动类（需 MySQL 数据源）

## 快速运行
```bash
# Docker Compose 起 Redis
cd Docker-Compose-Redis && docker compose up -d
# 确保 MySQL 中有 person 表
# 启动应用
cd SpringBoot-Redis-Cache-Breakdown && mvn spring-boot:run
curl http://localhost:8080/{id}
```

## 关键代码路径
- Service: `src/main/java/cn/z201/example/spring/redis/cache/breakdown/AppApplicationServiceImpl.java`
- Controller: `src/main/java/cn/z201/example/spring/redis/cache/breakdown/AppApplicationController.java`
- Config: `src/main/java/cn/z201/example/spring/redis/cache/breakdown/RedisConfig.java`
