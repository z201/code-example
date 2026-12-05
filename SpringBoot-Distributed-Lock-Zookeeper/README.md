# SpringBoot-Distributed-Lock-Zookeeper

## 说明
使用原生 Apache Zookeeper API 基于「临时顺序节点」实现分布式锁。加锁时在 `/LOCKS/L_` 下创建 EPHEMERAL_SEQUENTIAL 节点，获取子节点列表排序后判断自己是否为 index=0（拿到锁）；否则对上一个节点注册 Watcher，用 `LockSupport.park()` 阻塞等待，前置节点删除时回调唤醒当前线程。利用临时节点自动删除的特性防止客户端宕机导致的死锁。

## 核心类
| 类名 | 职责 |
|------|------|
| DistributedLockZookeeperTool | 核心加/解锁逻辑，临时顺序节点 + Watcher + LockSupport 队列锁 |
| ZookeeperConfig | Zookeeper 客户端 Bean，初始化 `/LOCKS` 持久化节点 |
| AppApplicationController | REST API 入口（示例） |

## 依赖中间件
- Zookeeper（Docker-Compose-Zookeeper），单机 127.0.0.1:2181

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Zookeeper && docker compose up -d
# 启动应用（端口 9010）
mvn spring-boot:run
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/distributed/zookeeper/
- 配置: src/main/resources/application-dev.yml
- 测试: src/test/java/cn/z201/example/distributed/zookeeper/AppApplicationTest.java
