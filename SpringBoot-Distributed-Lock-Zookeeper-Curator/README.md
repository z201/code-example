# SpringBoot-Distributed-Lock-Zookeeper-Curator

## 说明
使用 Apache Curator Framework 封装 Zookeeper 分布式锁。Curator 是 ZK 的高层客户端，内置重试策略、连接管理、各种 Recipe（分布式锁、Leader 选举、路径缓存等）。本模块展示 CuratorFramework 客户端创建（RetryNTimes 重试、多节点集群地址）、命名空间隔离（usingNamespace("lock-namespace")）、PERSISTENT 父节点自动创建、PathChildrenCache Watcher 监听子节点变化等特性，比原生 ZK API 更健壮、代码更简洁。

## 核心类
| 类名 | 职责 |
|------|------|
| DistributedLockZookeeperCuratorTool | Curator 分布式锁实现，PERSISTENT 父节点初始化 + releaseDistributedLock |
| CuratorConfiguration | CuratorFramework Bean 工厂，装配连接串、重试策略、超时参数 |
| AppApplicationController | REST API 入口（示例） |

## 依赖中间件
- Zookeeper 集群（Docker-Compose-Zookeeper-Curator），127.0.0.1:2181,2182,2183

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Zookeeper-Curator && docker compose up -d
# 启动应用（端口 9010）
mvn spring-boot:run
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/distributed/zookeeper/curator/
- 配置: src/main/resources/application-dev.yml
- 测试: src/test/java/cn/z201/example/distributed/zookeeper/curator/AppApplicationTest.java
