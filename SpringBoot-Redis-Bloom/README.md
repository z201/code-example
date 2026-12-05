# SpringBoot-Redis-Bloom

## 说明
本模块演示 Redis Bloom Filter（布隆过滤器）的使用。通过 RedisBloom 模块的 `bf.reserve`、`bf.add`、`bf.exists` 命令，利用 Spring Data Redis 配合 Lua 脚本实现布隆过滤器的初始化、元素添加和存在性判断，适用于解决缓存穿透问题。

## 核心类
- `BloomTool` — 布隆过滤器工具类，封装 init/add/exists 操作
- `AppApplicationController` — REST 控制器，提供简单的测试入口
- `AppApplication` — Spring Boot 启动类
- `RedisConfig` — Redis 序列化配置

## 快速运行
```bash
# Docker Compose 起 Redis（需安装 RedisBloom 插件）
cd Docker-Compose-Redis && docker compose up -d
# 启动应用
cd SpringBoot-Redis-Bloom && mvn spring-boot:run
```

## 关键代码路径
- Tool: `src/main/java/cn/z201/example/spring/redis/bloom/BloomTool.java`
- Controller: `src/main/java/cn/z201/example/spring/redis/bloom/AppApplicationController.java`
- Config: `src/main/java/cn/z201/example/spring/redis/bloom/RedisConfig.java`
