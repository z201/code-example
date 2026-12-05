# SpringBoot-Redis-Scan

## 说明
本模块演示 Redis SCAN 系列增量迭代命令。通过 Spring Data Redis 底层连接执行 SCAN、HSCAN、SSCAN、ZSCAN，避免 KEYS 命令阻塞 Redis。支持按 pattern 匹配、指定 count，是大数据量下遍历键空间的推荐方式。

## 核心类
- `ScanTool` — 扫描工具类，封装 scan/hScan/sScan/zScan 四种扫描
- `AppApplicationController` — REST 控制器（演示入口）
- `RedisConfig` — RedisTemplate 序列化配置
- `AppApplication` — Spring Boot 启动类

## 快速运行
```bash
# Docker Compose 起 Redis
cd Docker-Compose-Redis && docker compose up -d
# 启动应用
cd SpringBoot-Redis-Scan && mvn spring-boot:run
```

## 关键代码路径
- Tool: `src/main/java/cn/z201/example/spring/redis/scan/ScanTool.java`
- Controller: `src/main/java/cn/z201/example/spring/redis/scan/AppApplicationController.java`
- Config: `src/main/java/cn/z201/example/spring/redis/scan/RedisConfig.java`
