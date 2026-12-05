# SpringBoot-Distributed-Lock-Redis

## 说明
基于 Redis SETNX 原子操作实现分布式锁。加锁使用 `RedisTemplate.opsForValue().setIfAbsent()`，配合过期时间防死锁，支持自旋重试（最多 3 次，每次 acquireTimeout 内每 100ms 轮询）；释放锁通过 Lua 脚本保证「比对 value + 删除」的原子性，避免 A 线程释放 B 线程的锁。演示了 Spring Boot + Lettuce 连接池下 Redis 分布式锁的完整实现。

## 核心类
| 类名 | 职责 |
|------|------|
| AppApplicationController | REST API 入口，GET /{id} 尝试加锁 |
| DistributedLockRedisTool | 核心加/解锁逻辑，setIfAbsent + 自旋重试 + Lua 脚本释放 |
| RedisConfig | Lettuce RedisTemplate 序列化配置（Jackson2Json 序列化 value） |

## 依赖中间件
- Redis（Docker-Compose-Redis），端口 6379，密码 `redis_pwd`

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Redis && docker compose up -d
# 运行单元测试
mvn test
# 启动应用（端口 9009）
mvn spring-boot:run
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/distributed/redis/
- 配置: src/main/resources/application-dev.yml
- 测试: src/test/java/cn/z201/example/distributed/redis/AppApplicationTest.java
