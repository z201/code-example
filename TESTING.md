# code-example 集成测试规范

> Phase 3 集成测试体系 SOP · 更新于 2026-12-06 · HEAD `8982847`

---

## 1. 门禁等级

| 等级 | 含义 | 要求 |
|---|---|---|
| **L1** | Unit Test | 纯单元测试，不需要中间件 |
| **L2** | IntegrationTCase + `@Disabled` | 有测试类但被禁用 |
| **L3** | IntegrationTCase ✅ 真实跑通 | 中间件真实连接、SQL 真实执行、断言真实通过 |

**Phase 3 目标**：全部 16 个 IntegrationTCase 从 L2 升级到 L3 ✅

---

## 2. run-integration.sh 用法

### 最简（临时栈，自动起中间件）

```bash
cd test-env/scripts
./run-integration.sh --module SpringBoot-Mybatis-Explain
# 自动: docker compose up → mvn failsafe:integration-test → 收集报告
```

### 手动指定中间件

```bash
./run-integration.sh --profile mysql redis zookeeper
./run-integration.sh --override redis-cluster --profile redis
```

### 连外部 MySQL（准生产已有中间件，只跑测试）

```bash
MYSQL_PORT=3306 MYSQL_PASSWORD=123456 ./run-integration.sh --module SpringBoot-Distributed-Lock-Mysql
```

### 参数速查

| 参数 | 说明 | 示例 |
|---|---|---|
| `--module <name>` | 自动匹配 module-profiles.yaml | `SpringBoot-Redis-Bloom` |
| `--profile <p>` | 手动指定中间件（可重复） | `mysql` / `redis` / `zookeeper` / `all` |
| `--override <name>` | 集群拓扑覆盖 | `redis-cluster` / `redis-sentinel` / `zk-cluster` |
| `MYSQL_PORT` | 外部 MySQL 端口，默认 `3307`（临时栈） | `3306`（准生产） |
| `MYSQL_PASSWORD` | 外部 MySQL 密码，默认 `root`（临时栈） | `123456`（准生产） |
| `MYSQL_DB` | 数据库名覆盖，默认按模块自动匹配 | `docker_mybatis_explain` |

### run-integration.sh 内部流程

```
Step 1: docker compose up -d --profile ${mysql|redis|zookeeper|all}
Step 2: 等 healthy (最多 60s)
Step 2.5: docker exec -i mysql < test-env/config/mysql-init-all.sql
Step 3: mvn -pl ${MODULE} failsafe:integration-test
          -Pintegration-test                         ← 只用这个 profile
          -Dspring.profiles.active=test
          -Dspring.sql.init.mode=never                ← 禁用 Spring Boot 自动 schema 加载
          -Dspring.datasource.url=jdbc:mysql://${MYSQL_PORT}/${MYSQL_DB}?...  ← 完整 URL 覆盖
          -Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver      ← 强制 MySQL Driver
          -Dspring.datasource.username=root -Dspring.datasource.password=${MYSQL_PASSWORD}
          -Dmysql.host=127.0.0.1 -Dmysql.port=${MYSQL_PORT}
          -Dspring.redis.host=127.0.0.1 -Dspring.redis.port=6380
          -Dzookeeper.address=127.0.0.1:2182
Step 4: 收集 failsafe-reports + jacoco 到 reports/code-example/<module>/<timestamp>/
Step 5: docker compose down -v
```

### 临时栈 vs 准生产

| | 临时栈（`./run-integration.sh` 自动起） | 准生产（服务器已有） |
|---|---|---|
| MySQL 端口 | **3307** | **3306** |
| MySQL 密码 | **root** | **123456** |
| Redis 端口 | **6380** | **6379** |
| ZK 端口 | **2182** | **2181** |
| 启动 | `docker compose up -d` | 手动或 docker ps 已在跑 |
| 用法 | 直接 `./run-integration.sh --module XXX` | `MYSQL_PORT=3306 MYSQL_PASSWORD=123456 ./run-integration.sh --module XXX` |

---

## 3. 数据库命名规范

### 规则

- 去掉 `SpringBoot-` 前缀的模块名，全小写，下划线连接
- 去掉历史遗留的 `docker_` / `spring_` 冗余前缀
- 直接用模块核心语义词

### 完整映射表

| 模块 | 新库名 |
|---|---|
| SpringBoot-Distributed-Lock-Mysql | `distributed_lock_mysql` |
| SpringBoot-Distributed-Lock-Mysql | `distributed_lock_mysql` |
| SpringBoot-Redis-Cache-Breakdown | `redis_cache_breakdown` |
| SpringBoot-Dynamic-Data-Source | `dynamic_data_source` |
| SpringBoot-Mybatis-Audit | `mybatis_audit` |
| SpringBoot-Mybatis-Batch | `mybatis_batch` |
| SpringBoot-Mybatis-Explain | `mybatis_explain` |
| SpringBoot-Mybatis-Snowflake | `mybatis_snowflake` |
| SpringBoot-Mysql-Redis | `docker_mysql_redis` |
| SpringBoot-Test-Mock | `spring_test_mock` |

> 命名逻辑：`echo ${MODULE_NAME#SpringBoot-} | tr '[:upper:]' '[:lower:]'` 基本可机器推导
> 例外：`docker_mysql_redis`（用户指定保留 `docker_`）、`spring_test_mock`（用户指定保留 `spring_`）

### 全链路同步点

数据库名变更需同步修改 4 处：

```
① SpringBoot-*/src/main/resources/application-*.yml    ← JDBC URL 里的库名
② test-env/config/mysql-init-all.sql                   ← CREATE DATABASE + CREATE TABLE
③ test-env/scripts/run-integration.sh 的 MYSQL_DB case ← 模块→库名映射
④ 远程准生产 MySQL: DROP 旧库 + 重灌新 init SQL        ← 真实数据迁移
```

---

## 4. 临时栈架构

### compose base.yaml

```yaml
# 端口偏移（与准生产 3306/6379/2181 无冲突）
mysql:     image mysql:8.0.23     ports: 3307 → 3306
redis:     image redis:6.2.17     ports: 6380 → 6379
zookeeper: image zookeeper:3.9.5  ports: 2182 → 2181
```

profile 选择：

```bash
docker compose up -d --profile mysql            # 只起 MySQL
docker compose up -d --profile mysql redis      # 起 MySQL + Redis
docker compose up -d --profile all               # 全起
```

### module-profiles.yaml 模块映射

```yaml
SpringBoot-Distributed-Lock-Mysql:       mysql
SpringBoot-Mybatis-Audit:                mysql
SpringBoot-Mybatis-Batch:                mysql
SpringBoot-Mybatis-Explain:              mysql
SpringBoot-Mybatis-Snowflake:            mysql
SpringBoot-Dynamic-Data-Source:          mysql redis
SpringBoot-Mysql-Redis:                  mysql redis
SpringBoot-Redis-Cache-Breakdown:        mysql redis
SpringBoot-Test-Mock:                    mysql redis
SpringBoot-Distributed-Lock-Redis:       redis
SpringBoot-Redis-Bloom:                  redis
SpringBoot-Redis-Geo:                    redis
SpringBoot-Redis-Scan:                   redis
SpringBoot-Distributed-Lock-Zookeeper:   zookeeper
SpringBoot-Distributed-Lock-Zookeeper-Curator: zookeeper
```

### MySQL 初始化 SQL

`test-env/config/mysql-init-all.sql` — 7 个库的建库建表（`CREATE DATABASE IF NOT EXISTS` 幂等）

**不**用 Docker entrypoint `/docker-entrypoint-initdb.d/` — MySQL 8.0.23 对 bind mount `.sql` 有 `batch_readline` bug
改用 `docker exec -i mysql < init.sql` 手动执行

---

## 5. 踩坑修复速查表

| 现象 | 根因 | 修复 |
|---|---|---|
| `"No tests to run"` | parent pom `local` profile `activeByDefault=true` 且 `skip.integration.test=true` | **已删 local profile**，只用 `-Pintegration-test` |
| `"Failed to determine suitable jdbc url"` | Maven `-Dxxx` 不是 JVM System Properties → Spring Boot `${}` 读不到 | 直接硬传完整 `-Dspring.datasource.url=` |
| `"H2 Driver claims to not accept jdbcUrl"` | classpath 有 H2（test scope），被 DriverManager 优先选中 | **已删 H2 依赖**，或强制 `-Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver` |
| Spring Boot 启动额外跑 schema.sql | `DataSourceScriptDatabaseInitializer` 默认开启 | `-Dspring.sql.init.mode=never` |
| `${mysql.host}` 不解析 | Maven `-D` 属性不进 Spring Boot PropertySource | 硬传完整 URL 是最简单的解法 |
| `${key:default}` 嵌套陷阱 | `${mysql.host:127}:${mysql.port:3306}` 整个被当成一个占位符 | 去掉 default value 或硬传 URL |
| MySQL entrypoint 崩溃 | bind mount `.sql` + MySQL 8.0.23 `batch_readline` bug | `docker exec -i mysql < init.sql` |
| MyBatis Mapper 找不到 | `@MapperScan` 包路径缺 `spring.` 层 | 修全限定包名 |
| AspectJ pointcut 报错 | `@annotation()` 包路径缺全限定 | 修 pointcut |
| logback contextName 冲突 | 硬编码 `<contextName>` 跨模块冲突 | 移除 |

---

## 6. L3 模块清单（16 IntegrationTCase 全通）

### MySQL 模块

| 模块 | 库名 | 中间件 | IntegrationTCase |
|---|---|---|---|
| Mybatis-Explain | `mybatis_explain` | MySQL 8 | `AppApplicationIntegrationTCase` ✅ |
| Mybatis-Snowflake | `mybatis_snowflake` | MySQL 8 | `AppApplicationIntegrationTCase` ✅ |
| Mybatis-Batch | `mybatis_batch` | MySQL 8 | ✅ |
| Mybatis-Audit | `mybatis_audit` | MySQL 8 | ✅ |
| Distributed-Lock-Mysql | `distributed_lock_mysql` | MySQL 8 | ✅ |
| Dynamic-Data-Source | `dynamic_data_source` | MySQL 8 + Redis | ✅ |

### Redis 模块

| 模块 | 中间件 | IntegrationTCase |
|---|---|---|
| Redis-Bloom | Redis | ✅ |
| Redis-Geo | Redis | ✅ |
| Redis-Scan | Redis | ✅ |
| Redisson | Redis | ✅ |
| Distributed-Lock-Redis | Redis | ✅ |
| Redis-Cache-Breakdown | MySQL + Redis | ✅ |

### Zookeeper 模块

| 模块 | 中间件 | IntegrationTCase |
|---|---|---|
| Distributed-Lock-Zookeeper | Zookeeper | ✅ |
| Distributed-Lock-Zookeeper-Curator | Zookeeper | ✅ |

### 无中间件硬依赖

| 模块 | IntegrationTCase |
|---|---|
| Email | ✅ |
| Mdc-Log | ✅ |
| WebClient | ✅ |
| Test-Mock | ✅（Mockito `@MockBean`） |

---

## 7. 远程环境

### Git 双远程

```
origin:  https://github.com/z201/code-example.git
server:  root@192.168.31.161:/home/workspace/code-example/  (git updateInstead, push 直接写)
```

准生产服务器 `192.168.31.161`（OpenEuler 6.6）已在跑：
- MySQL 8.0.23 → 3306（password `123456`）
- Redis 6.2.17 → 6379
- Zookeeper 3.9.5 → 2181

### 远程 reports 目录

```
/home/workspace/reports/code-example/<module>/<YYYYMMDD_HHMMSS>/
├── failsafe-reports/       ← surefire/failsafe XML + txt
└── jacoco/                 ← 覆盖率报告
```

### 直接在远程跑（不依赖本地）

```bash
ssh root@192.168.31.161 '
  cd /home/workspace/code-example
  MYSQL_PORT=3306 MYSQL_PASSWORD=123456 \
    bash test-env/scripts/run-integration.sh --module SpringBoot-Mybatis-Explain
'
```

---

## 8. Phase 4：多 DB 适配 + 补强补全（规划中）

> 触发条件: Phase 3 commit `feb0d4f` 之后启动
> 优先级: PostgreSQL 深化（P4-1~P4-5）> Phase 3 遗留补强（P4-6~P4-A）

### PostgreSQL 兼容性（P4-1 ~ P4-5）

| Step | 任务 | 类型 |
|---|---|---|
| P4-1 | 调研: MyBatis XML MySQL 专属 SQL 扫描（`AUTO_INCREMENT` / 反引号 / `LIMIT` / `IF NOT EXISTS` / `ENGINE=InnoDB`） | 调研 |
| P4-2 | compose override 加 postgres 服务 | 基建 |
| P4-3 | PostgreSQL init SQL（与 `mysql-init-all.sql` 一一对应） | 基建 |
| P4-4 | run-integration.sh 加 `--db mysql\|postgres` 参数 + DataSource 抽象 | SOP |
| P4-5 | 9 个 MySQL 模块的 PostgreSQL IntegrationTCase | 测试 |

### Phase 3 遗留补强（P4-6 ~ P4-A）

| Step | 任务 | 来源 | 优先级 |
|---|---|---|---|
| P4-6 | **Mysql-Redis 补 IntegrationTCase** — module-profiles.yaml 声明 `mysql redis` 但无真实测试 | Phase 3 功能缺失 | 🟢 Quick Win |
| P4-7 | Redis-Delayed-Queue IntegrationTCase（可选，当前 L1 Mock 已够） | Phase 3 可选补强 | 🟢 Low |
| P4-8 | Lucene IntegrationTCase 远程验证（无中间件，本地跑通即可） | Phase 3 可选补强 | 🟢 Low |
| P4-9 | **GitHub Dependabot 3 漏洞**（2 high + 1 moderate，未明确影响面） | Phase 3 安全收尾 | 🟢 Low |
| P4-A | IDE JDK 同步（IntelliJ / VS Code → `~/.sdkman/candidates/java/current`） | 手动配置 | 🟢 Quick Win |

---

## 9. IDE JDK 配置

当前 SDKMAN 路径：`~/.sdkman/candidates/java/current`（JDK 17）

### IntelliJ IDEA

```
File → Project Structure → Project SDK → 选 JDK 17
File → Settings → Build → Build Tools → Maven → Runner → JRE → 选同 JDK
```

### VS Code

```json
// .vscode/settings.json
{
  "java.jdt.ls.java.home": "/Users/zengqingfeng/.sdkman/candidates/java/current"
}
```

---

## 10. 快速索引

| 需求 | 去哪里 |
|---|---|
| 跑某个模块集成测试 | `test-env/scripts/run-integration.sh --module XXX` |
| 加新中间件到临时栈 | `test-env/compose/base.yaml` 加 service + profiles |
| 新模块的中间件声明 | `test-env/config/module-profiles.yaml` |
| 加新数据库的 init SQL | `test-env/config/mysql-init-all.sql` |
| 改模块数据库名 | 同步 4 处（见 §3） |
| 远程准生产直接跑 | `MYSQL_PORT=3306 MYSQL_PASSWORD=123456 bash run-integration.sh --module XXX` |
| 看测试报告 | `/home/workspace/reports/code-example/<module>/<ts>/failsafe-reports/` |
