# Code Example 项目
> 明镜止水，见微知著

[![Version](https://img.shields.io/badge/version-1.1.0-blue.svg)](https://github.com/z201/code-java-example)
[![Java](https://img.shields.io/badge/Java-1.8-orange.svg)](https://adoptium.net/)
[![SpringBoot](https://img.shields.io/badge/SpringBoot-2.7.18-green.svg)](https://spring.io/projects/spring-boot)
[![License](https://img.shields.io/badge/license-Apache%202.0-blue.svg)](./LICENSE)

本项目是一个综合性的 Java 技术示例集合，涵盖 Spring Boot、Redis、MySQL、Zookeeper 等多个技术领域的实践案例。

## 项目结构

```
code-java-example/
├── pom.xml                       # 父 POM，统一版本管理
├── Bom/pom.xml                   # BOM 依赖管理（Spring Boot/Cloud/MyBatis 等）
├── Java-*/ (4个)                 # Java 基础工具模块
├── Spring-*/ (3个)               # Spring 核心示例
├── SpringBoot-*/ (26个)          # Spring Boot 应用模块
├── infra/                        # 🆕 统一基础设施（Phase 4 Config as Environment）
│   ├── compose/                  #   骨架层（base + cluster override，全 ${VAR}）
│   ├── override/                 #   场景差异化层（dev/test/staging 安全规格）
│   ├── middleware/                #   中间件配置归档（my.cnf / redis.conf / jaas.conf）
│   ├── config/                    #   环境变量契约 + module-profiles.yaml
│   └── scripts/                   #   run-integration.sh + watch-stacks.sh
└── docs/                          # 调研报告 + 规范文档
```

## 中间件使用情况

### 数据存储
| 中间件名称 | 版本 | 用途说明 |
|-----------|------|----------|
| Redis | 6.2.17 | 分布式缓存、布隆过滤器、延迟队列、地理位置服务 |
| MySQL | 8.0.23 | 关系型数据库，支持动态数据源、审计、批处理等功能 |

### 分布式协调
| 中间件名称 | 版本 | 用途说明 |
|-----------|------|----------|
| Zookeeper | 3.9.5 | 分布式锁实现 |
| Redis Sentinel | 6.2.17 | Redis 高可用方案 |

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

### 统一入口：`infra/`（Phase 4 已闭环 ✅）

`infra/` 是唯一正确的基础设施入口，采用 Config as Environment + 场景 override 分层架构：

| 目录 | 职责 | 说明 |
|------|------|------|
| `infra/compose/` | **骨架层** | 只有服务结构，所有值走 `${VAR}`；4 个文件（base + 3 cluster override） |
| `infra/override/` | **场景层** | 三场景差异化安全规格；dev（宽松）/ test（中等）/ staging（严格） |
| `infra/middleware/` | **中间件配置层** | my.cnf / redis.conf / sentinel.conf / zoo.conf / jaas.conf |
| `infra/config/` | **环境变量层** | `.env.example`（提交 Git）+ `.env` / `.env.staging`（.gitignore） |
| `infra/scripts/` | **SOP 层** | `run-integration.sh` 零硬编码，全部从 `.env` 读 |

### 三场景安全规格矩阵

| 安全项 | dev-local | test-e2e | staging |
|--------|-----------|----------|---------|
| 密码管理 | `.env` + `${VAR}` | `.env` + `${VAR}` | `.env.staging` + chmod 600 |
| password 强度 | root | root | **强密码** |
| cap_drop | 可无 | [ALL] + NET_RAW | [ALL] + NET_RAW + seccomp |
| read_only rootfs | 可读写 | ✅ | ✅ + writable data mount |
| resources limits | 可缺省 | ✅ 必须有 | ✅ 必须有 + reservations |
| healthcheck | 可简单 | 必须有 + start_period | 同左 + logging rotate |
| ZK ALLOW_ANON | yes | yes | **no（JAAS）** |

### Healthcheck 设计约束

> 2026-12-07 远程验证后沉淀的硬规则，任何人修改 healthcheck 必须遵守：

| 组件 | 命令 | 注意事项 |
|------|------|----------|
| MySQL | `mysqladmin ping -h localhost -p${MYSQL_ROOT_PASSWORD}` | `CMD`（不是 CMD-SHELL），不依赖 shell |
| Redis | `redis-cli ping` | `CMD-SHELL`，密码变量在 compose 层传，健康检查兜底无密码 |
| **Zookeeper** | **`bash -c 'echo ruok > /dev/tcp/localhost/2181'`** | **必须显式 bash -c！`CMD-SHELL` 用 `/bin/sh`（dash），dash 不支持 `/dev/tcp`**，会报 `Directory nonexistent` |

ZK 集群三节点（zk1 / zk2 / zk3）的 healthcheck **全部在 zk-cluster.yaml 里自己定义**，override/test.yaml 里的 `zookeeper:` 匹配不到 cluster 新增的 `zookeeper2/3`（Compose 按服务名精确匹配）。

ZK 集群启动顺序：zk1 → zk2（等 zk1 healthy）→ zk3（等 zk1 + zk2 都 healthy，quorum 已形成）。

---

### 快速启动命令

```bash
# 🔶 最常用：集成测试一键跑
./infra/scripts/run-integration.sh --module SpringBoot-Mybatis-Explain
./infra/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Zookeeper-Curator
./infra/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Mysql --env .env.staging

# 🟢 本地开发（最宽松，bind mount data 方便 IDE 调试）
docker compose --env-file infra/config/.env \
  -f infra/compose/base.yaml -f infra/override/dev.yaml \
  --profile mysql up -d

# 🔵 集成测试临时栈（中等安全，cap_drop + read_only + resources）
docker compose --env-file infra/config/.env \
  -f infra/compose/base.yaml -f infra/override/test.yaml \
  --profile redis up -d

# 🔵 + Redis 主从集群
docker compose --env-file infra/config/.env \
  -f infra/compose/base.yaml -f infra/compose/redis-cluster.yaml -f infra/override/test.yaml \
  --profile redis up -d

# 🔴 ZK 3 节点集群 + staging 安全基线
docker compose --env-file infra/config/.env.staging \
  -f infra/compose/base.yaml -f infra/compose/zk-cluster.yaml -f infra/override/staging.yaml \
  --profile zookeeper up -d

# 🛑 销毁临时栈（零残留）
docker compose down -v
```

## Dockerfile

本项目是技术示例集合，**无生产部署目标**，14 个模块级 Dockerfile 已全部删除。仅保留一份方法论参考模板：

- [`infra/Dockerfile.template`](./infra/Dockerfile.template) — 标准模板（openjdk:8-jre-slim · 固定 jar 名 `docker-app.jar` · exec 模式 ENTRYPOINT · 非 root 运行 · cgroup 感知 JVM 参数）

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
# 🔶 推荐：用 run-integration.sh 一键起临时栈 → 跑测试 → 自动销毁
./infra/scripts/run-integration.sh --module SpringBoot-Redis-Bloom

# 🟢 手动起本地 MySQL
docker compose --env-file infra/config/.env \
  -f infra/compose/base.yaml -f infra/override/dev.yaml \
  --profile mysql up -d

# 🔵 手动起 Redis 主从集群（集成测试级别安全）
docker compose --env-file infra/config/.env \
  -f infra/compose/base.yaml -f infra/compose/redis-cluster.yaml -f infra/override/test.yaml \
  --profile redis up -d

# 🔴 准生产（需强密码 + ZK JAAS）
docker compose --env-file infra/config/.env.staging \
  -f infra/compose/base.yaml -f infra/override/staging.yaml \
  --profile mysql --profile redis --profile zookeeper up -d
```

### 5. 运行示例
每个 SpringBoot 模块都是独立的可执行应用：
```bash
cd SpringBoot-Redis-Bloom
mvn spring-boot:run -Pdev
```

### 6. Docker 镜像（方法论参考）

本项目无生产部署目标，**全部 14 个模块级 Dockerfile 已删除**。如需容器化部署，参考 [`infra/Dockerfile.template`](./infra/Dockerfile.template)，核心要点：

- 固定 jar 名 `docker-app.jar`，避免 `${MODULE}-${VERSION}.jar` 拼写漂移
- `exec java` 模式 ENTRYPOINT，SIGTERM 直达 JVM
- 非 root 用户运行 + cgroup 感知 JVM 参数（`${MEM_LIMIT}`）
- openjdk:8-jre-slim（JRE 而非 JDK，镜像体积小 ~130MB）

## Maven Profile

| Profile | `spring.profiles.active` | 说明 |
|---------|--------------------------|------|
| dev | dev | 只跑单元测试（本地日常开发） |
| integration-test | test | 只跑集成测试（配合 `infra/scripts/run-integration.sh`） |
| test | test | 全跑（CI 用） |

## 许可证

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](https://opensource.org/licenses/Apache-2.0)

本项目采用 Apache License 2.0 许可证，详见 [LICENSE](LICENSE) 文件。

## 版本历史

### 1.1.1 (2026-12-07)
- 🐛 **修复 Zookeeper healthcheck 永远超时**（三层根因）
  1. `CMD-SHELL` 默认 `/bin/sh`（dash），dash 不支持 `/dev/tcp`，每一次探针都必 fail → 全部改为显式 `bash -c`
  2. zk-cluster.yaml 的 zookeeper2/3 无 start_period（Compose override 按服务名精确匹配，匹配不到 cluster 新增节点）
  3. base.yaml 全组件（mysql/redis/zk）也无 start_period 兜底；zk3 depends_on 链不完整（只等 zk1 不等 zk2）
- 📝 **Phase 4 正式闭环**：README Docker Compose 章节同步实际状态（6 个 Docker-Compose-* 目录已 git rm、14 个模块级 Dockerfile 已删、pom 版本 2.7.18、Maven Profile 去掉 local/prod）
- 🔧 **IntegrationTCase 修复**：SpringBoot-Distributed-Lock-Zookeeper 补 `ZooDefs` / `CreateMode` import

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
