# Java-Jmh-Snowflake

## 说明
基于经典 Snowflake 算法的分布式 ID 生成器实现，使用 JMH（Java Microbenchmark Harness）对其生成性能进行基准测试。Snowflake 算法通过时间戳 + 数据中心 ID + 机器 ID + 毫秒内序列 4 部分组合成 64 位唯一 ID，支持单机每秒百万级 ID 生成。

## 核心类
| 类名 | 职责 |
|------|------|
| SnowflakeDistributeId | 雪花算法核心实现，线程安全的 nextId() |
| SnowflakeDistributeIdTest | JMH 基准测试入口，@Benchmark 注解测试吞吐量 |

## 依赖中间件
- 无

## 快速运行
```bash
# 编译
mvn compile
# 运行 JMH 基准测试
mvn test -Dtest=SnowflakeDistributeIdTest -Pdev
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/snowflake/SnowflakeDistributeId.java
- 测试: src/test/java/cn/z201/example/snowflake/SnowflakeDistributeIdTest.java
