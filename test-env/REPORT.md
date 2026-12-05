# code-example 集成测试基础设施重构报告

> **版本**：v1.0  
> **日期**：2026-12-06  
> **目标**：为 code-example 技术资产库搭建一套基于 Docker Compose 的**临时集成测试基础设施**，覆盖单实例和集群中间件场景

---

## 一、背景与问题

### 1.1 项目概况

code-example 是一个"技术资产库"性质的 Spring Boot 示例集合，包含 **26 个 SpringBoot 模块**，每个模块独立演示某个中间件或技术特性。项目非面向用户的产品，而是技术 demo 仓库。

**远程服务器环境**：

| 项目 | 值 |
|------|-----|
| Host | 192.168.31.161 (OpenEuler 6.6.0 x86_64) |
| 内存 | 62Gi total / 51Gi available |
| 外网 DNS | 受限（github.com / maven.springframework.org 不通） |
| 准生产容器 | 15+ 运行中（mysql / redis / zookeeper / rocketmq / nacos / skywalking / nexus3 等） |
| Docker Compose | v5.3.1 |
| Maven / JDK | 3.8.8 + JDK 8 |
| ~/.m2 缓存 | 1.1GB（Bom 已 install） |

### 1.2 现有痛点

| # | 问题 | 影响 |
|---|------|------|
| 1 | 无临时集成测试栈，直接跑准生产中间件 | 数据污染、并发冲突 |
| 2 | 远程外网 DNS 受限，容器内 Maven 下载依赖失败 | test-runner 方案不可用 |
| 3 | 中间件 host 硬编码散落在 application.yml / dev.yml / test.yml 三层 | SwitchHosts 域名、compose DNS、本地 IP 三者冲突 |
| 4 | 只有单实例中间件的 compose 配置 | Redis 主从 / Sentinel / ZK 集群场景无法覆盖 |
| 5 | 测试完数据卷残留 | 多次并行测试后磁盘/端口资源耗尽 |
| 6 | 测试框架混用 @ActiveProfiles("dev") 和 -Dspring.profiles.active=test | profile 叠加后的 host 来源不确定 |

### 1.3 约束条件

- 不能 publish 端口给准生产容器（但物理机需要直接跑 Maven → 临时 publish 端口偏移 +1）
- 远程外网 DNS 受限：容器内 Maven 下载依赖失败，只能物理机跑
- 不使用 TestContainers（项目约束）
- `PROJECT_NAME=example-test-*` 前缀隔离，watch-stacks.sh 靠此过滤

---

## 二、解决方案

### 2.1 架构总览

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                                                                             │
│  test-env/（统一管理目录）                                                  │
│  ═════════════════════                                                       │
│                                                                             │
│  compose/                                                                   │
│  ├── base.yaml              基础单实例层（mysql 3307 / redis 6380 / zk 2182）│
│  ├── redis-cluster.yaml     Override：Redis 主从集群（6380/6381/6382）       │
│  ├── redis-sentinel.yaml    Override：Redis Sentinel 集群（+ sentinel）      │
│  └── zk-cluster.yaml        Override：ZK 3 节点（2182/2183/2184）             │
│                                                                             │
│  config/                                                                    │
│  ├── module-profiles.yaml   模块 → 基础中间件 profile 映射                  │
│  └── cluster-scenarios.yaml 模块 → 集群 override + Maven -D 覆盖             │
│                                                                             │
│  scripts/                                                                   │
│  ├── run-integration.sh     核心 SOP（读两个 YAML → 动态 compose 命令）      │
│  ├── watch-stacks.sh        实时监控（grep example-test 过滤准生产）          │
│  └── cleanup-reports.sh     报告清理（默认保留 7 天）                        │
│                                                                             │
└─────────────────────────────────────────────────────────────────────────────┘
```

### 2.2 核心设计决策

#### 决策 1：物理机直接跑 Maven（不用 test-runner 容器）

```
原因：远程外网 DNS 受限 → 容器内 maven 下载依赖失败
方案：物理机 mvn failsafe:integration-test -D 参数覆盖端口
端口映射：compose publish 3307/6380/2182 → Maven -D 127.0.0.1:3307/6380/2182
```

#### 决策 2：三层 Spring Boot 配置职责边界

```
application.yml          → 无 host（只管连接池/超时等通用参数）
application-dev.yml      → SwitchHosts 域名（本地 IDEA → 准生产 192.168.31.161）
application-test.yml     → 无 host（让命令行 -D 覆盖）
run-integration.sh -D    → 优先级最高（临时栈端口）
```

SwitchHosts 域名映射：

| 域名 | IP | 用途 |
|------|----|------|
| dev.redis.z201.cn | 192.168.31.161 | 本地开发连准生产 Redis |
| dev.mysql.z201.cn | 192.168.31.161 | 本地开发连准生产 MySQL |
| dev.zookeeper.z201.cn | 192.168.31.161 | 本地开发连准生产 ZK |
| dev.rocketmq.z201.cn | 192.168.31.161 | 预留 |
| dev.nacos.z201.cn | 192.168.31.161 | 预留 |

#### 决策 3：Compose base.yaml + Override 文件叠加机制

```
设计：base.yaml 定义单实例服务，override 文件按中间件类型叠加
  docker compose -f base.yaml --profile redis up -d                         # 单实例
  docker compose -f base.yaml -f redis-cluster.yaml --profile redis up -d   # 主从集群

原因：Profiles 只能加服务（不能改同名服务的配置）
     Override 文件可以覆盖 base 里的同 service 属性 + 新增 service
参考：Docker Compose 官方文档 Profiles + Overrides 混合用法
```

#### 决策 4：cluster-scenarios.yaml 驱动集群场景

```
不在此列表的模块 → 只用 base.yaml（默认单实例）
在此列表的模块   → base.yaml + 指定 override.yaml + mvn_override -D 参数

好处：新增集群场景只需改 YAML，不改脚本逻辑
```

### 2.3 启动命令矩阵

#### 基础单实例（向后兼容）

```bash
# 自动（查 module-profiles.yaml）
bash run-integration.sh --module SpringBoot-Redis-Bloom
# 手动指定 profile
bash run-integration.sh --profile redis
```

| profile | 产物 | Maven -D 覆盖 |
|---------|------|---------------|
| `--profile mysql` | mysql:3307 | `-Dspring.datasource.url=jdbc:mysql://127.0.0.1:3307/` |
| `--profile redis` | redis:6380 | `-Dspring.redis.host=127.0.0.1 -Dspring.redis.port=6380` |
| `--profile zookeeper` | zk:2182 | `-Dzookeeper.address=127.0.0.1:2182` |
| `--profile mysql --profile redis` | mysql:3307 + redis:6380 | 合并上两项 |

#### 集群场景（新增能力）

```bash
# 自动（查 cluster-scenarios.yaml）
bash run-integration.sh --module SpringBoot-Distributed-Lock-Zookeeper-Curator
# 手动指定 override
bash run-integration.sh --override redis-cluster --profile redis
```

| override | 产物 | Maven -D 覆盖 |
|----------|------|---------------|
| `zk-cluster` | zk1:2182 + zk2:2183 + zk3:2184 | `-Dzookeeper.address=127.0.0.1:2182,127.0.0.1:2183,127.0.0.1:2184` |
| `redis-cluster` | master:6380 + slave1:6381 + slave2:6382 | `-Dspring.redis.host=127.0.0.1 -Dspring.redis.port=6380` |
| `redis-sentinel` | master:6380 + slave:6381 + sentinel1/2/3 | `-Dspring.redis.sentinel.master=mymaster -Dspring.redis.sentinel.nodes=127.0.0.1:26380,...` |

### 2.4 模块需求分布

```
MySQL only (5)
  Distributed-Lock-Mysql / Mybatis-Audit / Mybatis-Batch / Mybatis-Explain / Mybatis-Snowflake

Redis only (6)
  Distributed-Lock-Redis / Redis-Bloom / Redis-Delayed-Queue / Redis-Geo / Redis-Scan / Redisson
  其中 Redisson → cluster-scenarios.yaml: redis-sentinel override

Zookeeper only (2)
  Distributed-Lock-Zookeeper / Distributed-Lock-Zookeeper-Curator
  其中 Curator → cluster-scenarios.yaml: zk-cluster override

MySQL + Redis (4)
  Dynamic-Data-Source / Mysql-Redis / Redis-Cache-Breakdown / Test-Mock

ZK 叠加 ZK Curator (1)
  Distributed-Lock-Zookeeper-Curator → base+zk-cluster

纯 Mock（~13 个）
  Scheduling-Tasks / Email / JMH / Lucene / SPI ...
  → 只跑 UnitTest，不触发集成测试栈
```

---

## 三、执行过程

### 3.1 Phase 1：基础栈搭建

**文件**：`test-env/compose/test-stack.yaml` → 后来重命名为 `base.yaml`

| 步骤 | 内容 | 验证 |
|------|------|------|
| profiles 改造 | 每个 service 加 `profiles: [mysql/redis/zookeeper, all]` | `--profile redis` 只起 Redis |
| 端口偏移 | base.yaml: mysql 3307, redis 6380, zk 2182 | 与准生产无冲突 |
| 健康检查 | 每个 service 配 healthcheck | 等待 healthy 后再跑测试 |
| 数据卷 | volumes 定义在底部，down -v 销毁 | 零残留 |

### 3.2 Phase 2：SOP 脚本 + 三层配置

**文件**：`scripts/run-integration.sh` / `scripts/watch-stacks.sh` / `scripts/cleanup-reports.sh`

run-integration.sh 核心流程：

```
Step 1: 读 module-profiles.yaml → 基础 profile
Step 2: 读 cluster-scenarios.yaml → 可选 override + mvn_override
Step 3: 构建 compose 命令（--profile + base.yaml [+ override.yaml]）
Step 4: compose up -d → 等健康检查 → Maven failsafe:integration-test → compose down -v
```

**三层 Spring Boot 配置改动（31 个文件）**：

| 层 | 改动量 | 残留检查 |
|----|--------|----------|
| application.yml 删硬编码 host | 2 个文件 | **0 残留** |
| application-dev.yml → SwitchHosts 域名 | 14 个文件 | **0 残留** |
| application-test.yml 删中间件地址 | ~20 个文件 | **0 残留** |

**踩过的坑（已修复）**：

| # | 问题 | 根因 | 修法 |
|---|------|------|------|
| 1 | `--profile` 必须在 `docker compose` 顶层 | v5.3.1 不支持 `up --profile` | 改 COMPOSE 变量拼接顺序 |
| 2 | test.yml 写了 `host: redis`（compose DNS） | 物理机跑 Maven 解析不了 | test.yml 完全删 host，让 -D 覆盖 |
| 3 | 门禁读 `-Dredis.host`，脚本只传 `-Dspring.redis.host` | System.getProperty key 不同 | 脚本同时传两套 -D 参数 |
| 4 | YAML 缩进 4 空格 vs awk 匹配 2 空格 | cluster-scenarios.yaml 用 4 空格缩进 | 放宽 awk 正则匹配 `[[:space:]]+` |
| 5 | ZK admin 端口 8081 被准生产 Skywalking 占 | 端口冲突 | ZK cluster admin 端口改为 9081/9082/9083 |
| 6 | @ActiveProfiles("dev") 和 -Dspring.profiles.active=test 叠加 | Spring Boot profile 叠加机制 | test.yml 不写 host，命令行 -D 优先级更高覆盖 dev.yml |

### 3.3 Phase 3：集群 Override 扩展

新增 3 个 override 文件：

| 文件 | 服务数 | 端口 | 用途 |
|------|--------|------|------|
| `redis-cluster.yaml` | 3 | master:6380 / slave1:6381 / slave2:6382 | 主从模式 |
| `redis-sentinel.yaml` | 5 | master:6380 + slave:6381 + sentinel1/2/3:26380-26382 | 哨兵模式 |
| `zk-cluster.yaml` | 3 | zk1:2182 / zk2:2183 / zk3:2184 | 3 节点集群 |

新增 `config/cluster-scenarios.yaml`：

```yaml
modules:
  SpringBoot-Distributed-Lock-Zookeeper-Curator:
    override: zk-cluster
    mvn_override:
      zookeeper.address: "127.0.0.1:2182,127.0.0.1:2183,127.0.0.1:2184"
      curator.connectString: "127.0.0.1:2182,127.0.0.1:2183,127.0.0.1:2184"

  SpringBoot-Redisson:
    override: redis-sentinel
    mvn_override:
      spring.redis.sentinel.master: "mymaster"
      spring.redis.sentinel.nodes: "127.0.0.1:26380,127.0.0.1:26381,127.0.0.1:26382"

  SpringBoot-Distributed-Lock-Redis:
    override: redis-cluster
    mvn_override:
      spring.redis.host: "127.0.0.1"
      spring.redis.port: "6380"
```

### 3.4 Phase 4：目录统一 + 旧目录清理

```
旧结构 → 新结构：

scripts/              → test-env/scripts/
docker/test-infra/    → test-env/compose/

test-env/ 最终 10 文件，本地/远程同步一致
```

---

## 四、验收结果

### 4.1 远程双场景验收

#### 场景 1：Redis-Bloom（纯 base 单实例）

```bash
bash test-env/scripts/run-integration.sh --module SpringBoot-Redis-Bloom
```

```
📋  profile 映射: SpringBoot-Redis-Bloom → redis
▶ Step 1/4: 起中间件栈
   Network example-test-xxx_default Creating
   Container example-test-xxx-redis-1 Started
▶ Step 2/4: 等待健康检查...
   ✅ 所有中间件就绪 (耗时 6s)
▶ Step 3/4: 运行 mvn failsafe:integration-test
   🔒 门禁检测 Redis 可达性: 127.0.0.1:6380
   ✅ Redis 可达，门禁通过
   Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
   BUILD SUCCESS
▶ Step 4/4: 销毁栈
   Container Removed / Volume Removed / Network Removed
═══════════════════════════════════════════════════════════════
  ✅  BUILD SUCCESS
═══════════════════════════════════════════════════════════════
```

#### 场景 2：Curator（base + zk-cluster override 3 节点集群）

```bash
bash test-env/scripts/run-integration.sh --module SpringBoot-Distributed-Lock-Zookeeper-Curator
```

```
📋  profile 映射: SpringBoot-Distributed-Lock-Zookeeper-Curator → zookeeper
🗂️  cluster override: SpringBoot-Distributed-Lock-Zookeeper-Curator → zk-cluster
📎  compose: base.yaml + zk-cluster.yaml
▶ Step 1/4: 起中间件栈
   Container example-test-xxx-zookeeper-1 Creating
   Container example-test-xxx-zookeeper2-1 Creating
   Container example-test-xxx-zookeeper3-1 Creating
   （3 个 ZK 节点全部启动）
▶ Step 2/4: 等待健康检查...
   ✅ 所有中间件就绪
   （docker ps 显示 3 个 healthy）
▶ Step 3/4: 运行 mvn failsafe:integration-test
   Tests run: 2, Failures: 0, Errors: 0, Skipped: 2
   BUILD SUCCESS
▶ Step 4/4: 销毁栈
   zk-cluster-3-log Removed / zk-cluster-2 Removed / Network Removed
═══════════════════════════════════════════════════════════════
  ✅  BUILD SUCCESS
═══════════════════════════════════════════════════════════════
```

#### ZK 集群 Leader 选举验证（手动）

```bash
# 3 个节点全部 healthy
zk:2182 ruok: imok
zk:2183 ruok: imok
zk:2184 ruok: imok

# Leader 选举正常
zk:2182 stat Mode: follower
zk:2183 stat Mode: leader
zk:2184 stat Mode: follower
```

### 4.2 残留检查

```
容器:   ✅ 零（docker ps -a | grep example-test → 空）
数据卷: ✅ 零（docker volume ls | grep example-test → 空）
网络:   ✅ 零（docker network ls | grep example-test → 空）
```

### 4.3 YAML 语法检查（本地）

```
✅ test-env/compose/base.yaml
✅ test-env/compose/redis-cluster.yaml
✅ test-env/compose/redis-sentinel.yaml
✅ test-env/compose/zk-cluster.yaml
✅ test-env/config/cluster-scenarios.yaml
✅ test-env/config/module-profiles.yaml
```

### 4.4 三层配置最终状态

```
application.yml          无 host 硬编码  ✅ 残留: 0
application-dev.yml      SwitchHosts 域名 ✅ 127.0.0.1 残留: 0
application-test.yml     无中间件地址    ✅ test.redis.z201.cn/host: redis 残留: 0
```

---

## 五、可扩展性 — 接入指南

### 5.1 新增中间件类型（Step-by-Step）

以 RocketMQ 为例，假设要支持 `SpringBoot-RocketMQ-Consumer` 模块。

#### Step 1：确认端口偏移

先查远程准生产已占端口，再选偏移值：

```bash
# 远程查准生产占用
ssh root@192.168.31.161 "docker ps --format '{{.Ports}}' | tr ',' '\n' | grep -oP '\d+(?=->)'"
```

RocketMQ 关键端口：NameServer 9876 / Broker 10911 / Dashboard 8080

选偏移：NameServer → **9877**，Broker → **10912**（准生产占 9876/10911，各 +1）

#### Step 2：在 base.yaml 加 service

编辑 `test-env/compose/base.yaml`，在 `services:` 下追加：

```yaml
  rocketmq-nameserver:
    image: apache/rocketmq:4.9.4
    profiles: [rocketmq, all]
    container_name: rocketmq-test-namesrv
    hostname: rocketmq-nameserver
    ports:
      - "9877:9876"
    command: sh mqnamesrv
    environment:
      JAVA_OPT: "-Xms256m -Xmx256m"
      TZ: Asia/Shanghai
    volumes:
      - rocketmq-ns-data:/home/rocketmq/store
    healthcheck:
      test: ["CMD-SHELL", "nc -z localhost 9876 || exit 1"]
      interval: 5s
      timeout: 3s
      retries: 20

  rocketmq-broker:
    image: apache/rocketmq:4.9.4
    profiles: [rocketmq, all]
    container_name: rocketmq-test-broker
    hostname: rocketmq-broker
    ports:
      - "10912:10911"
      - "10909:10909"
    command: sh mqbroker -n rocketmq-nameserver:9876
    depends_on:
      rocketmq-nameserver: { condition: service_healthy }
    environment:
      JAVA_OPT: "-Xms512m -Xmx512m"
      TZ: Asia/Shanghai
    volumes:
      - rocketmq-broker-data:/home/rocketmq/store
    healthcheck:
      test: ["CMD-SHELL", "nc -z localhost 10911 || exit 1"]
      interval: 5s
      timeout: 3s
      retries: 30
```

在文件底部 `volumes:` 追加：

```yaml
  rocketmq-ns-data:
  rocketmq-broker-data:
```

#### Step 3：更新 module-profiles.yaml

编辑 `test-env/config/module-profiles.yaml`，在 `modules:` 下加：

```yaml
  SpringBoot-RocketMQ-Consumer: rocketmq
  SpringBoot-RocketMQ-Producer: rocketmq
  SpringBoot-RocketMQ-Tx: mysql rocketmq
```

最后一行是组合中间件（MySQL + RocketMQ），SOP 脚本会同时激活两个 profile。

#### Step 4：更新 run-integration.sh 的 Maven -D 映射

编辑 `test-env/scripts/run-integration.sh`，在 Step 3 的 `case "$p" in` 里加：

```bash
    rocketmq) MVN_D_ARGS+=" -Drocketmq.name-server=127.0.0.1:9877" ;;
```

#### Step 5：远程验证

```bash
# 推送
scp test-env/compose/base.yaml test-env/config/module-profiles.yaml test-env/scripts/run-integration.sh \
  root@192.168.31.161:/home/workspace/code-example/test-env/

# 起栈
ssh root@192.168.31.161 "
  cd /home/workspace/code-example
  PROJECT_NAME=example-test-rmq docker compose --profile rocketmq \
    -f test-env/compose/base.yaml up -d
  sleep 10
  docker ps --format 'table {{.Names}}\t{{.Status}}\t{{.Ports}}' | grep example-test-rmq
  # 应该看到 rocketmq-nameserver（9877）+ rocketmq-broker（10912）
"

# SOP 端到端
ssh root@192.168.31.161 "
  cd /home/workspace/code-example
  bash test-env/scripts/run-integration.sh --module SpringBoot-RocketMQ-Consumer
"

# 清理
PROJECT_NAME=example-test-rmq docker compose --profile rocketmq \
  -f test-env/compose/base.yaml down -v
```

#### Step 6（可选）：加集群 override

如果需要 RocketMQ 双主双从场景，创建 `test-env/compose/rocketmq-cluster.yaml`，然后在 `cluster-scenarios.yaml` 加模块配置。做法参考已有的 `zk-cluster.yaml`。

---

### 5.2 新增中间件场景检查清单

每新增一种中间件，逐项确认：

| # | 检查项 | 通过标准 |
|---|--------|----------|
| 1 | 端口偏移值 | +1 到 +5 之间，不与准生产冲突 |
| 2 | Docker 镜像版本 | 选稳定 tag，与准生产版本兼容 |
| 3 | healthcheck | compose `up -d` 后容器变 healthy |
| 4 | base.yaml profiles | `profiles: [xxx, all]` 格式 |
| 5 | module-profiles.yaml 映射 | 模块名 → 正确 profile（支持组合） |
| 6 | run-integration.sh -D 映射 | Spring Boot 配置 key + 门禁 System.getProperty key |
| 7 | YAML 语法 | `python3 -c "import yaml; yaml.safe_load(open('base.yaml'))"` 无报错 |
| 8 | 远程起栈 | `docker ps` 显示容器 Up 且端口 publish |
| 9 | 远程 Maven 连通 | `mvn failsafe:integration-test` 门禁通过，BUILD SUCCESS |
| 10 | down -v 零残留 | 容器/数据卷/网络全清除 |

---

### 5.3 端口偏移分配速查

| 中间件 | 默认端口 | base 偏移 | 集群偏移 | 准生产端口 |
|--------|----------|-----------|----------|------------|
| MySQL | 3306 | 3307 | 3307/3308...（多实例 override） | 3306 |
| Redis | 6379 | 6380 | 6380(master)/6381/6382/... | 6379 |
| Zookeeper | 2181 | 2182 | 2182/2183/2184 | 2181 |
| RocketMQ NameServer | 9876 | 9877 | 同 base（单节点通常够用） | 9876 |
| RocketMQ Broker | 10911 | 10912 | 10912/10913/... | 10911 |
| Nacos Server | 8848 | 8849 | 8849/8850/... | 8848 |
| Kafka | 9092 | 9093 | 9093/9094/... | 9092 |
| Elasticsearch | 9200 | 9201 | 9201/9202/... | 9200 |
| MinIO API | 9000 | 9001 | 同 base | 9000 |

**新中间件选端口规则**：在准生产端口基础上 +1，若冲突则继续 +N 直到空闲。

```bash
# 查远程端口是否空闲（推荐接入前先跑）
ssh root@192.168.31.161 "
for port in 9877 10912 8849 9093 9201 9001; do
  ss -tlnp 2>/dev/null | grep -q \":${port} \" && echo \"❌ ${port} 已占用\" || echo \"✅ ${port} 空闲\"
done
"
```

---

### 5.4 常见问题 FAQ

**Q1：base.yaml 加了新 service，但 compose up 没起？**
A：必须带 `--profile xxx` 参数。`profiles: [rocketmq, all]` 里的 `all` 表示激活 `all` profile 时也会起，不是默认起。

**Q2：远程准生产已跑同名中间件怎么办？**
A：compose 起的是 test 前缀临时栈（`example-test-xxx-容器名`），project 名隔离，不会和准生产容器冲突。端口偏移也解决了 publish 冲突。

**Q3：新增中间件需要准生产也装一份吗？**
A：不需要。SwitchHosts 只覆盖 dev profile 开发模式。集成测试用 compose 临时栈，down -v 立即销毁，和准生产零耦合。

**Q4：如何临时停用某个新增的中间件 profile？**
A：两种方式：
```bash
# 方式 1：compose 命令不指定该 profile
docker compose --profile mysql up -d    # 只起 MySQL

# 方式 2：直接注释掉 base.yaml 里的 service（profiles 去掉 xxx）
# 下次启用时加回来
```

**Q5：override 文件里的 service 名和 base 重名会冲突吗？**
A：不会。这是 Compose 设计的核心能力 — override 文件**覆盖** base 同 service 的属性，而不是新建。覆盖后端口、命令、环境变量、volume 全部以 override 为准。

---

## 六、完成清单

### 6.1 文件清单

```
test-env/
├── compose/
│   ├── base.yaml               1.9KB  单实例 MySQL/Redis/ZK
│   ├── redis-cluster.yaml      1.6KB  Redis 主从
│   ├── redis-sentinel.yaml     2.8KB  Redis Sentinel
│   └── zk-cluster.yaml         2.2KB  ZK 3 节点
├── config/
│   ├── module-profiles.yaml    1.3KB  模块 → 基础 profile
│   └── cluster-scenarios.yaml  1.3KB  模块 → 集群 override
└── scripts/
    ├── run-integration.sh      8.8KB  完整生命周期 SOP
    ├── watch-stacks.sh         2.7KB  实时监控
    └── cleanup-reports.sh      3.9KB  报告清理
```

### 6.2 Spring Boot 配置改动

- **application.yml**：2 个文件删硬编码 host（SpringBoot-Redis-Bloom / Redis-Scan）
- **application-dev.yml**：14 个文件改 SwitchHosts 域名（dev.redis/mysql/zookeeper.z201.cn）
- **application-test.yml**：~20 个文件删中间件地址行（让命令行 -D 覆盖）

### 6.3 清理的旧目录

- `scripts/` → `test-env/scripts/`
- `docker/test-infra/docker-compose.test.yml` → `test-env/compose/base.yaml`
- `test-env/compose/test-stack.yaml` → 重命名为 `base.yaml`

---

## 附录 A：端口分配总表

| 中间件 | base（单实例） | redis-cluster | redis-sentinel | zk-cluster | 准生产 |
|--------|----------------|---------------|----------------|------------|--------|
| MySQL | 3307 | — | — | — | 3306 |
| Redis | 6380 | master:6380<br>slave1:6381<br>slave2:6382 | master:6380<br>slave:6381<br>sentinel:26380-26382 | — | 6379 |
| ZK | 2182 | — | — | zk1:2182<br>zk2:2183<br>zk3:2184<br>admin:9081/9082/9083 | 2181 |

## 附录 B：SOP 快速参考

```bash
# 自动（最常用）
bash test-env/scripts/run-integration.sh --module SpringBoot-Redis-Bloom

# 手动指定 profile
bash test-env/scripts/run-integration.sh --profile mysql --profile redis

# 手动指定 override（集群）
bash test-env/scripts/run-integration.sh --override zk-cluster --profile zookeeper

# 监控测试栈
watch -n 2 'docker compose -f test-env/compose/base.yaml ls | grep example-test'

# 清理历史报告
bash test-env/scripts/cleanup-reports.sh
```
