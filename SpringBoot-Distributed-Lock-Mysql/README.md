# SpringBoot-Distributed-Lock-Mysql

## 说明
基于 MySQL 的唯一索引实现分布式互斥锁。核心思路是在 `distributed_lock` 表上对 `lock_id` 建唯一索引，并发 INSERT 时只有一个请求能成功（拿到锁），其余因唯一约束冲突返回 false；释放锁时先通过 `SELECT ... FOR UPDATE` 锁住行，校验 `lock_value` 匹配后再 DELETE，防止误删他人的锁。演示了 JDBC + JdbcTemplate 如何以最小成本实现跨进程互斥。

## 核心类
| 类名 | 职责 |
|------|------|
| AppApplicationController | REST API 入口，GET /{key}/{value} 加锁，GET /del/{key}/{value} 释放锁 |
| DistributedLockTool | 核心加/解锁逻辑，INSERT 抢锁 + SELECT FOR UPDATE + DELETE 解锁 |
| AppApplication | Spring Boot 启动类 |

## 依赖中间件
- MySQL（Docker-Compose-Mysql），端口 3310，库名 `distributed_lock_mysql`

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Mysql && docker compose up -d
# 运行单元测试（需先初始化 distributed_lock 表结构）
mvn test
# 启动应用（端口 9004）
mvn spring-boot:run
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/distributed/lock/
- 配置: src/main/resources/application-dev.yml
- 测试: src/test/java/cn/z201/example/distributed/lock/AppApplicationTest.java
