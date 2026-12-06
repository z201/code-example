# Code Example 项目
> 明镜止水，见微知著

[![Version](https://img.shields.io/badge/version-1.1.0-blue.svg)](https://github.com/z201/code-java-example)
[![Java](https://img.shields.io/badge/Java-1.8-orange.svg)](https://adoptium.net/)
[![SpringBoot](https://img.shields.io/badge/SpringBoot-2.7.6-green.svg)](https://spring.io/projects/spring-boot)
[![License](https://img.shields.io/badge/license-MIT-lightgrey.svg)](./LICENSE)

本项目是一个综合性的 Java 技术示例集合，涵盖 Spring Boot、Redis、MySQL、Zookeeper 等多个技术领域的实践案例。

## 项目结构

```
code-java-example/
├── pom.xml                       # 父 POM，统一版本管理
├── Bom/pom.xml                   # BOM 依赖管理（Spring Boot/Cloud/MyBatis 等）
├── Java-*/ (4个)                 # Java 基础工具模块
├── Spring-*/ (3个)               # Spring 核心示例
├── SpringBoot-*/ (26个)          # Spring Boot 应用模块
└── Docker-Compose-*/ (6个)       # 基础设施编排（独立于 Maven module）
```

## 中间件使用情况

### 数据存储
| 中间件名称 | 版本 | 用途说明 |
|-----------|------|----------|
| Redis | 5.0.6 | 分布式缓存、布隆过滤器、延迟队列、地理位置服务 |
| MySQL | 8.0 | 关系型数据库，支持动态数据源、审计、批处理等功能 |

### 分布式协调
| 中间件名称 | 版本 | 用途说明 |
|-----------|------|----------|
| Zookeeper | 3.8.6 | 分布式锁实现 |
| Redis Sentinel | 5.0.6 | Redis 高可用方案 |

## Maven 模块说明

### Java 基础工具模块
| 模块名称 | 主要功能 | 核心依赖 |
|---------|---------|----------|
| Java-Jmh-Snowflake | 雪花算法性能测试（JMH） | jmh-core |
| Java-Junit | JUnit 5 单元测试特性演示 | junit-jupiter |
| Java-Netty-Learning | Netty 基础学习 | netty-all |
| Java-Selenium-Tool | Selenium WebDriver 工具封装 | selenium-java |

### Spring 核心示例
| 模块名称 | 主要功能 | 核心依赖 |
|---------|---------|----------|
| Spring-Aop-Annotation | 注解式 AOP 切面实现 | spring-boot-starter-aop |
| Spring-Programming-Model | IoC 编程模型（BeanFactory/延迟注入等） | spring-context |
| Spring-SPI | Java SPI 与 Spring SPI 机制 | spring-core |

### Spring Boot 应用模块
| 模块名称 | 主要功能 | 核心依赖 |
|---------|---------|----------|
| SpringBoot-Aop-Log | 日志切面记录 | spring-boot-starter-aop |
| SpringBoot-Blocking-Queue | 阻塞队列应用 | spring-boot-starter-web |
| SpringBoot-Delayed-Message-Queue | 延迟消息队列 | spring-boot-starter-web |
| SpringBoot-Distributed-Lock-Mysql | MySQL 分布式锁 | spring-boot-starter-jdbc |
| SpringBoot-Distributed-Lock-Redis | Redis 分布式锁 | spring-boot-starter-data-redis |
| SpringBoot-Distributed-Lock-Zookeeper | Zookeeper 分布式锁 | zookeeper 3.8.6 |
| SpringBoot-Distributed-Lock-Zookeeper-Curator | Curator 集群锁 | curator-framework 4.2.0 |
| SpringBoot-Dynamic-Data-Source | 动态数据源切换 | mybatis-plus-boot-starter |
| SpringBoot-Email | 邮件发送服务 | spring-boot-starter-mail |
| SpringBoot-JMH | JMH 基准测试集成 | jmh-core |
| SpringBoot-Lucene | Lucene 全文检索 | lucene-core |
| SpringBoot-Mdc-Log | MDC 链路日志 | logback + slf4j |
| SpringBoot-Mybatis-Audit | MyBatis 审计日志 | mybatis-plus-boot-starter |
| SpringBoot-Mybatis-Batch | MyBatis 批处理 | mybatis-plus-boot-starter |
| SpringBoot-Mybatis-Explain | SQL 执行计划分析 | mybatis-plus-boot-starter |
| SpringBoot-Mybatis-Snowflake | MyBatis 雪花 ID | mybatis-plus-boot-starter |
| SpringBoot-Mysql-Redis | MySQL + Redis 综合示例 | spring-boot-starter-data-redis |
| SpringBoot-Redis-Bloom | Redis 布隆过滤器 | spring-boot-starter-data-redis |
| SpringBoot-Redis-Cache-Breakdown | 缓存击穿/穿透/雪崩处理 | spring-boot-starter-data-redis |
| SpringBoot-Redis-Delayed-Queue | Redis 延迟队列实现 | spring-boot-starter-data-redis |
| SpringBoot-Redis-Geo | Redis 地理位置服务 | spring-boot-starter-data-redis |
| SpringBoot-Redis-Scan | Redis SCAN 扫描优化 | spring-boot-starter-data-redis |
| SpringBoot-Redisson | Redisson 分布式锁客户端 | redisson |
| SpringBoot-Scheduling-Tasks | Spring 定时任务 | spring-boot-starter-web |
| SpringBoot-Test-Mock | 单元测试与 Mock 示例 | spring-boot-starter-test |
| SpringBoot-WebClient | WebClient 响应式客户端 | spring-boot-starter-webflux |

## Docker Compose 基础设施

项目包含 6 个独立的 Docker Compose 编排配置，位于 `Docker-Compose-*` 目录下：

| 目录 | 服务 | 说明 |
|------|------|------|
| Docker-Compose-Mysql | MySQL 8.0 | 含持久化卷、初始化脚本、健康检查 |
| Docker-Compose-Redis | Redis 5.0.6 | 单节点 Redis |
| Docker-Compose-Redis-Master-Slave | Redis 主从复制 | 1主2从 |
| Docker-Compose-Redis-Sentinel | Redis Sentinel | 3 Sentinel 高可用集群 |
| Docker-Compose-Zookeeper | Zookeeper 单机 | 3.8.6 版本 |
| Docker-Compose-Zookeeper-Curator | Zookeeper 集群 | 3节点 + Curator 客户端 |

## Dockerfile 应用

以下 Spring Boot 模块自带 Dockerfile，可直接构建镜像：

SpringBoot-Distributed-Lock-Mysql · SpringBoot-Distributed-Lock-Redis · SpringBoot-Dynamic-Data-Source · SpringBoot-Mybatis-Audit · SpringBoot-Mybatis-Batch · SpringBoot-Mybatis-Explain · SpringBoot-Mybatis-Snowflake · SpringBoot-Mysql-Redis · SpringBoot-Redis-Bloom · SpringBoot-Redis-Cache-Breakdown · SpringBoot-Redis-Delayed-Queue · SpringBoot-Redis-Scan · SpringBoot-Test-Mock · SpringBoot-WebClient

## 使用指南

### 1. 环境要求
- JDK 1.8+
- Maven 3.6+
- Docker & Docker Compose（可选，用于中间件）

### 2. 克隆项目
```bash
git clone https://github.com/z201/code-java-example.git
cd code-java-example
```

### 3. 构建项目
```bash
# 跳过测试快速构建
mvn clean install -DskipTests

# 运行全部测试
mvn clean test -Ptest
```

### 4. 启动基础设施
```bash
# 启动 Redis 主从
cd Docker-Compose-Redis-Master-Slave
docker-compose up -d

# 启动 MySQL
cd ../Docker-Compose-Mysql
docker-compose up -d
```

### 5. 运行示例
每个 SpringBoot 模块都是独立的可执行应用：
```bash
cd SpringBoot-Redis-Bloom
mvn spring-boot:run -Pdev
```

### 6. Docker 构建与运行
```bash
cd SpringBoot-Mysql-Redis

# 构建镜像
mvn clean package -DskipTests
docker build -t mysql-redis-example:1.1.0 .

# 运行容器
docker run -d -p 9004:9004 --name mysql-redis-example mysql-redis-example:1.1.0
```

## Maven Profile

| Profile | 说明 | skipTests |
|---------|------|-----------|
| local（默认） | 本地开发，跳过测试 | ✅ |
| dev | 运行单元测试 | ❌ |
| integration-test | 仅运行集成测试 | 单元测试跳过 |
| test | 运行全部测试 | ❌ |
| prod | 生产环境，跳过测试 | ✅ |

## 许可证

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

本项目采用 Apache License 2.0 许可证，详见 [LICENSE](LICENSE) 文件。

## 版本历史

### 1.1.0 (2026-12-05)
- 🐛 修复 Bom/pom.xml hutool.version 重复定义（保留 5.8.21）
- 🐛 修复 Java-Jmh-snowflake 目录名与 pom module 大小写不匹配
- 🐛 修复 Docker-Compose-Reids 拼写错误 → Docker-Compose-Redis
- 🐛 修复 README.ms 后缀异常 → 统一为 README.md
- 📝 更新根 README：修正模块名称、补全模块列表、修正中间件版本
- ✨ 项目基线版本升级为 1.1.0

### 1.0.0 (初始版本)
- 34 个 Maven 模块
- 6 个 Docker Compose 基础设施编排
