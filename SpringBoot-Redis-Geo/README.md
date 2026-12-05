# SpringBoot-Redis-Geo

## 说明
本模块演示 Redis GEO 地理位置能力。使用 Spring Data Redis 的 `opsForGeo()` API 实现坐标存储（GEOADD）、两点距离计算（GEODIST）、圆形范围搜索（GEORADIUS），适合附近的人、门店查找等 LBS 场景。

## 核心类
- `AppApplicationTest` — GEO 功能集成测试（添加点位、距离、范围查询）
- `RedisConfig` — RedisTemplate 和 StringRedisTemplate Bean 配置
- `AppApplication` — Spring Boot 启动类

## 快速运行
```bash
# Docker Compose 起 Redis
cd Docker-Compose-Redis && docker compose up -d
# 运行 GEO 测试（需先去掉 @Disabled 注解）
cd SpringBoot-Redis-Geo && mvn test -Ptest
```

## 关键代码路径
- Test: `src/test/java/cn/z201/redis/AppApplicationTest.java`
- Config: `src/main/java/cn/z201/example/spring/redis/geo/RedisConfig.java`
- App: `src/main/java/cn/z201/example/spring/redis/geo/AppApplication.java`
