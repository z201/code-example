# SpringBoot-Redis-Delayed-Queue

## 说明
本模块基于 Redis ZSet（有序集合）实现延迟队列。利用 ZSet 的 score 存储到期时间戳，启动时通过 `@PostConstruct` 开线程轮询到期任务，从队列中取出进行处理。适用于订单超时取消、预约到期提醒等场景。

## 核心类
- `DelayOrderImpl` — 延迟队列核心实现，线程轮询 + ZSet 操作
- `ItemDelayedI` — 实现 `java.util.concurrent.Delayed` 的延迟元素
- `OrderBo` — 订单业务对象（id、创建时间、截止时间）
- `RedisConfig` — RedisTemplate 序列化配置

## 快速运行
```bash
# Docker Compose 起 Redis
cd Docker-Compose-Redis && docker compose up -d
# 启动应用，观察日志中的延迟订单处理
cd SpringBoot-Redis-Delayed-Queue && mvn spring-boot:run
```

## 关键代码路径
- Impl: `src/main/java/cn/z201/example/spring/redis.delayed.queue/DelayOrderImpl.java`
- Delayed: `src/main/java/cn/z201/example/spring/redis.delayed.queue/ItemDelayedI.java`
- Model: `src/main/java/cn/z201/example/spring/redis.delayed.queue/OrderBo.java`
