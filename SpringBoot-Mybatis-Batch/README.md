# SpringBoot-Mybatis-Batch

## 说明
对比 MyBatis 批量插入的三种实现方式性能：① 单条循环 `insert()`；② XML Mapper 中 `<foreach>` 拼接的 `batchInsert`；③ `ExecutorType.BATCH` 模式下的 `SqlSession.flushStatements()`。通过 OpenJDK JMH 基准测试框架，分别在 10 / 100 / 1000 / 5000 条量级下压测，输出 JSON 格式 benchmark 报告，直观展示三种方案在吞吐量和平均耗时上的差异。

## 核心类
| 类名 | 职责 |
|------|------|
| BatchDao | 封装 ExecutorType.BATCH 的批量提交工具类，带 rollback 异常保护 |
| TableDataDao | MyBatis-Plus Mapper，提供单条 insert 和 XML foreach 批量插入 |
| AppApplicationJMHTest | JMH 基准测试入口，定义 @Benchmark 方法跑三种批量写入方案 |
| AppApplicationTest | 普通 JUnit 单元测试 |

## 依赖中间件
- MySQL（Docker-Compose-Mysql），端口 3312，库名 `docker_mybatis_batch`
- Redis（Docker-Compose-Redis），端口 6379

## 快速运行
```bash
# 起中间件
cd ../Docker-Compose-Mysql && docker compose up -d
cd ../Docker-Compose-Redis && docker compose up -d
# 运行 JMH 基准测试（生成 benchmark.json）
mvn test
```

## 关键代码路径
- 入口: src/main/java/cn/z201/example/spring/mybatis/batch/
- 测试: src/test/java/cn/z201/mybatis/AppApplicationJMHTest.java
- Mapper XML: src/main/resources/mapper/TableDataDao.xml
- 配置: src/main/resources/application-dev.yml
