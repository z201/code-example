# 测试规范

> **状态**：正式规范，Git 追踪
> **版本**：v1.0
> **关联**：实践落地见 `.workspace/TESTING_PRACTICE.md`

---

## 方法论

测试体系设计遵循四条并行线：**资产可检索** → **数据可重建** → **环境可复现** → **结论可追溯**。

| 工具 | 作用 | 本文档中的应用 |
|------|------|---------------|
| 测试金字塔 | 分配单元、集成、E2E 比例 | 第 2 章 分层定义 |
| 风险矩阵 | 决定测试深度与优先级 | 第 3 章 缺口分析 |
| 门禁分层 | 提交/合并/发布三级阻断 | 第 6 章 门禁体系 |
| 缺陷逃逸率 / 回归通过率 | 判断质量结论是否可信 | 第 7 章 度量口径 |

---

## 1. 分层定义

### 1.1 五层模型

| 层次 | 核心职责 | 执行速度 | 环境依赖 | 典型命名 |
|------|----------|----------|----------|----------|
| **L1 单元** | 核心逻辑、边界计算、纯方法行为 | 毫秒级 | 零 | `*UnitTest.java` |
| **L2 集成（无中间件）** | Spring Context 装配、切面 weaving、Bean 协作 | 秒级 | 仅 Spring 容器 | `*IntegrationTCase.java` |
| **L3 集成（有中间件）** | MySQL/Redis/ZK 真连、事务、分布式锁 | 秒级 | 真中间件 | `*IntegrationTCase.java` |
| **L4 静态审计** | 硬编码密码、AspectJ pointcut、依赖漏洞 | 毫秒级 | 零 | `*AuditTest.java` |
| **L0 性能基准** | TPS、P95、容量上限 | 分钟级 | 视场景 | `*Benchmark*.java` |

### 1.2 分层的强制归属

```
新增或修改代码时，按以下规则决定补什么测试：

纯逻辑（计算、转换、算法）
  └── 必须有 L1 UnitTest：Mock 依赖，覆盖正常/边界/异常三条路径

有外部依赖（MySQL/Redis/ZK/Postgres/RocketMQ/Nacos）
  └── 必须有 L3 IntegrationTCase（真连中间件，禁用 @MockBean 替换 @Component/@Aspect）
  └── 可以同时有 L1 UnitTest（Mock Dao/Mapper 测 Service 内部逻辑）

无中间件但有 Spring 容器（@Component / @Aspect / @Configuration）
  └── 必须有 L2 IntegrationTCase（@SpringBootTest contextLoads + 切面触发断言）

@SpringBootApplication 启动类 + Controller 端点
  └── 至少一个 L2/L3 IntegrationTCase 覆盖主路径
  └── 可以 Mock 外部依赖（Feign / MailSender），但不能 Mock @Component/@Aspect
```

### 1.3 每层的覆盖要求

> 只测正常路径的用例，等于没测。

| 层次 | 强制覆盖 | 禁止遗漏 |
|------|----------|----------|
| **L1 单元** | 主路径 + 边界条件（空值、极值、超长、并发）+ 至少一个异常路径 | 只测 happy path |
| **L2 集成** | Spring Context 启动 + Controller/Service 主路径 + 异常路径 + 切面触发断言（如有 @Aspect） | Mock 掉 @Aspect 或 @Component |
| **L3 集成** | 主路径 + 边界 + 异常 + 权限（未登录/越权/数据权限）+ 并发竞争（如有） | 硬编码中间件端口（3306/6379/2181） |
| **L4 静态** | 硬编码密码扫描 + AspectJ pointcut 存在性校验 + 依赖漏洞扫描 | 正则表达式覆盖所有模块 src/main/java |
| **L0 JMH** | 基线 + 容量 + 峰值三类分开设计 | 只有平均响应时间没有瓶颈定位 |

---

## 2. Mock 策略

### 2.1 规则矩阵

| 场景 | 允许 | 禁止 | 原因 |
|------|------|------|------|
| L1 UnitTest 测 Service | `@Mock Dao` + `Mockito.when()` | `@MockBean Dao` | 不需要启动 Spring 容器，Mock 足够快 |
| L2 IntegrationTCase 测 Controller | `@SpringBootTest` + MockMvc | `@MockBean MyAspect` | 切面临时被替换 → 永远不会 weaving → 假绿 |
| L2 IntegrationTCase 测 Bean 协作 | 真 Bean | `@MockBean MyComponent` | 业务逻辑被替换 → 不验证真实协作关系 |
| L3 IntegrationTCase 测 SQL | 真连 MySQL/PG | `@MockBean Dao` | 不验证 SQL 正确性、事务行为、方言兼容性 |
| 外部 HTTP 依赖 | `@MockBean FeignClient` 或 WireMock | — | 不引入网络不确定性 |
| 异步消息 | `@MockBean MessagePublisher` 或 embedded broker | — | 除非专门测消息队列集成 |

### 2.2 切面触发断言

> @Aspect 切面是最容易被静默跳过的组件——单元测试 `new Bean()` 不触发 weaving，IntegrationTCase 如果 Mock 了切面类也跳过。

**三层加固模式**：

```
Layer 1: 静态审计测试（CI 自动跑，零成本）
  → 正则提取 execution/@annotation 包路径
  → 验证目标包在项目 src/main/java 下真实存在

Layer 2: 切面触发可观测字段
  → 每个 @Aspect 加 public static final AtomicInteger INTERCEPT_COUNT
  → around() / before() / after() 入口 increment

Layer 3: IntegrationTCase 断言
  → @BeforeEach reset INTERCEPT_COUNT
  → 调用 Controller Bean / MockMvc 触发
  → assertTrue(INTERCEPT_COUNT.get() >= 1)
```

---

## 3. 风险矩阵（缺口分析）

> 方法论：双钻发散（列全量缺口）→ 收敛（风险高 × 成本低 = 先做）

### 3.1 优先级判定

| 缺口类型 | 风险 | 实现成本 | 优先级 | 典型案例 |
|----------|:----:|:--------:|:------:|----------|
| **门禁漏扫**（failIfNoTests=false） | 🔴 | 🟢 | **P0** | 写了 IntegrationTCase 但命名不匹配 → 静默跳过 |
| **覆盖率报告缺失** | 🟡 | 🟢 | **P0** | Jacoco prepare-agent 已配置但 report 没启用 |
| **分层归属不清晰** | 🟡 | 🟡 | **P1** | L2/L3 同名 IntegrationTCase，不知道该不该起栈 |
| **Mock 策略不统一** | 🟡 | 🟡 | **P1** | 有的模块 Mock @Aspect 有的不 → 测试深度不一致 |
| **门禁阻断未挂 CI** | 🔴 | 🔴 | **P3** | 无 CI → 门禁靠自觉 → 测试失败不阻断交付 |
| **性能基线缺失** | 🟡 | 🔴 | **P3** | 不知道"正常响应时间" → 无法判断"慢" |
| **SAST 安全扫描** | 🟡 | 🟡 | **P3** | Dependabot 覆盖依赖漏洞，但静态代码安全无自动 |
| **Flaky 无治理机制** | 🟡 | 🟢 | **P2** | 发现 flaky 靠发现者修，无流程 |
| **契约测试缺失** | 🟢 | 🟡 | **P3** | 项目无真实前端 → REST Assured 价值有限 |

**判断原则**：

- **P0**：一行配置就能修，但不修会直接导致测试被静默跳过或无法被观测
- **P1**：需要统一规则但不引入新技术
- **P2**：需要建立流程但技术栈已有
- **P3**：需要引入新基础设施或决策层拍板

---

## 4. 禁止事项

| 禁止 | 原因 | 替代方案 |
|------|------|----------|
| UnitTest 用 `new MyAspect()` 验证切面 | @Aspect 不 weaving → 切面逻辑永远不执行 → 假绿 | 放到 L2/L3，用 INTERCEPT_COUNT 断言 |
| IntegrationTCase 用 `@MockBean` Mock `@Aspect` / `@Component` | 业务逻辑被替换 → 不验证真实协作 → 假绿 | 不要 Mock 切面和业务组件 |
| 只测 happy path 的 IntegrationTCase | 等于没测 | 主路径 + 边界 + 异常三条路径必须覆盖 |
| 注释掉测试来让构建通过 | 训练团队习惯性跳过 → 门禁形同虚设 | 发现 flaky → 记录 issue → 限期修复 |
| IntegrationTCase 硬编码中间件端口 | 环境切换时全部失效 | 从 `-D` 参数或环境变量读取 |
| JVM 参数中出现连续 `--` 的 XML 注释 | Maven POM 解析失败 | 把 `--profile` 这类参数拆到独立注释行 |
| 单参数重载歧义（`success(T)` vs `success(String)`） | Java 编译器优先选更具体的版本，导致 String 永远匹配 String 版 | 给 String 版加 Javadoc 警告；测试用非 String 类型避开 |

---

## 5. 环境隔离标准

### 5.1 三层配置职责边界

```
application.yml         → 通用参数（连接池、超时、序列化），不写 host/port
application-dev.yml     → dev-local 场景，用 SwitchHosts 域名
application-test.yml    → 空的，不写中间件地址，由 run-integration.sh -D 参数覆盖
run-integration.sh      → 动态生成 -D 参数，优先级最高
.env                    → 变量契约，不在 Git 追踪的 .env.staging 里放敏感值
```

### 5.2 零残留集成测试栈

| 项目 | 要求 |
|------|------|
| COMPOSE_PROJECT_NAME | 统一前缀 `example-test-*`，隔离准生产栈 |
| 端口 | 零物理机 publish，仅 compose 内部网络通信 |
| 数据卷 | named volume + `docker compose down -v` 测试结束销毁 |
| 初始化 | run-integration.sh 按模块动态查找 SQL 文件，仅加载当前测试所需 |
| 报告 | 远程统一收集到 `/home/workspace/reports/<项目名>/<模块>/<时间戳>/` |

---

## 6. 门禁体系

### 6.1 三级门禁

| 层级 | 时机 | 检查内容 | 失败处理 |
|------|------|----------|----------|
| **提交门禁** | git commit 前 | L1 UnitTest 全过 + L4 静态审计 | **阻断 commit** |
| **合并门禁** | PR 合入主分支 | L2/L3 IntegrationTCase 全过 + 覆盖率报告 | **阻断合并** + 通知调用方 |
| **发布门禁** | 准生产部署前 | 全模块远程通过 + 安全扫描无高风险 | **阻断发布** + 回到候选版本 |

### 6.2 门禁不可跳过

> 一条能被随时跳过的门禁，等于没有门禁。

| 场景 | 规范 |
|------|------|
| 临时 `@Disabled("issue-xxx flaky")` | 必须关联 issue 号 + 设定失效日期 + 超过 30 天没修复则阻塞 release |
| `-DskipITs=true` 跳过集成测试 | 只能本地开发调试，commit 时不能带 |
| 临时注释掉测试断言 | 禁止。要么修复要么 @Disabled + issue |
| CI 中用 `mvn -DfailIfNoTests=false` | 禁止，本地调试才用 |

### 6.3 Flaky 治理

> 最危险的不是失败本身，而是训练团队习惯性重跑。

```
发现 → 在执行日志标记 [flaky]
隔离 → 单独 issue，标签 flaky，附重跑 3 次的结果
分类 → 环境 flaky（端口冲突/网络）vs 逻辑 flaky（时序/竞态）
限期 → 环境 7 天内，逻辑 3 天内
逾期 → issue 标签变红，纳入月度质量 review
```

---

## 7. 质量度量体系

> 指标看趋势与结构，不看单点数字，也不用于追责个人。

### 7.1 四个核心指标

| 指标 | 口径 | 用途 |
|------|------|------|
| **缺陷逃逸率** | 上线后发现的缺陷 / (上线前 + 上线后) 总缺陷 × 100% | 判断测试是否守住准出 |
| **回归通过率** | 门禁一次通过次数 / 门禁总触发次数 × 100% | 判断用例与环境是否可信 |
| **门禁拦截数** | 各层门禁拦下的问题数量 | 判断门禁是否真的在跑 |
| **自动化稳定性** | 排除环境原因后的重跑通过率 × 100% | 判断维护成本是否失控 |

### 7.2 覆盖率定位

> 覆盖率只作为投入参考，不作为准出依据。

| 正确 | 错误 |
|------|------|
| "这个模块覆盖率 30%，但三条路径都测到了" | "我们覆盖率 80%，质量很好" |
| "L2/L3 门禁拦截数占 80%，这两层最有效" | "覆盖率不够 50% 不能合入" |

---

## 8. 工程化原则

> 工程化解决的是可重复。手工测试的结论依赖执行者——换个人、换个数据、换个环境，结果就不同。

| 可重复要素 | 工程化做法 | 判断 |
|-----------|-----------|------|
| **用例可被检索、组合与复跑** | 按层打标签，与需求条目关联，定期清理失效用例 | 无标签的用例无法按风险选跑 |
| **数据可按场景重建** | 数据工厂按场景构造，不依赖生产数据 | 手工导数无法复现失败 |
| **环境可由配置重建** | 环境即代码，中间件与外部依赖可替换 | 环境差异是假失败的主要来源 |
| **结论可追溯** | 报告统一留存，能按提交与制品回溯当次执行了什么 | 门禁规则变更走评审，不允许临时注释掉检查来放行 |

---

*规范版本：v1.0*  
*撰写日期：2026-12-07*  
*适用范围：Spring Boot 2.7 / JDK 8 项目*
