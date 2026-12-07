# 测试规范

> **状态**：正式规范，Git 追踪
> **版本**：v2.0（v1.0 补全理论基础 + Mermaid 图示）
> **关联**：实践落地见 `.workspace/TESTING_PRACTICE.md`

---

## 方法论

测试体系设计遵循四条并行线：**资产可检索** → **数据可重建** → **环境可复现** → **结论可追溯**。

| 工具 | 作用 | 应用章节 |
|------|------|----------|
| 测试金字塔 | 分配单元、集成、E2E 比例 | §1 分层定义 |
| 风险矩阵（概率 × 影响） | 决定测试深度与优先级 | §3 缺口分析 |
| 门禁分层 | 提交/合并/发布三级阻断 | §6 门禁体系 |
| 缺陷逃逸率 / 回归通过率 | 判断质量结论是否可信 | §7 度量口径 |

---

## §0 理论基础

> 本章集中记录行业公认的测试工程化原则，每条来自公开文献或 Google / Meta / ThoughtWorks 等公司的工程实践。规范正文（§1–§8）的每条规则都能在本章找到依据。

### 0.1 测试金字塔（Mike Cohn / Martin Fowler）

测试金字塔是 Mike Cohn 在《Succeeding with Agile》中提出、Martin Fowler 广泛传播的**分层数量模型**：

```
                    ┌─── 少量 E2E（端到端）───┐
                   ╱  穿透真实 UI / 真实链路   ╲  10%
                  ╱                              ╲
             ┌─── 服务级集成测试 ───┐
            ╱    Service / API / DB   ╲            20–30%
           ╱                            ╲
          └─── 大量单元测试 ───┘
              毫秒级反馈、零依赖、低成本              60–70%
```

底层最多的原因：隔离度最高、反馈最快（毫秒级）、维护成本最低，能以极低代价发现局部逻辑回归。越往上层，一个用例覆盖的代码面越广但定位粒度越粗、执行时间越长、对中间件和网络的依赖越多——所以数量应逐层递减。

**反模式**：**冰淇淋锥**（Ice Cream Cone）或**纸杯蛋糕**（Cupcake）——把重心倒放在 UI / E2E 层，结果测试套件跑一次几十分钟、flaky 率高、开发者不敢跑，久而久之整个测试体系形同虚设。

### 0.2 风险矩阵（概率 × 影响 × 可探测性）

风险矩阵以**发生概率 × 影响严重度 × 可探测性**（部分框架再加"客户暴露面"）的乘积得到一个风险优先级数（RPN），用来给测试资源排优先级：

| 风险层级 | 概率 | 影响 | 测试深度 |
|----------|:----:|:----:|----------|
| **P0 必须深测** | 🔴 高 | 🔴 高 | 探索性测试 + 多组数据变体 + 与利益相关者评审 |
| **P1 高影响低概率** | 🟢 低 | 🔴 高 | 针对性回归 + 明确自动回滚机制 |
| **P2 高频低影响** | 🔴 高 | 🟢 低 | 完整单测覆盖 + 定期清理冗余用例 |
| **P3 低风险边缘** | 🟢 低 | 🟢 低 | 静态扫描 + 少量冒烟 |

矩阵的价值在于**提供可辩护的决策框架**，避免"功能 A 重要所以要全量回归"或"这个模块刚改完所以多测几轮"这种缺乏系统性的凭感觉分配。

### 0.3 缺陷逃逸率（Defect Escape Rate）

$$
\text{缺陷逃逸率} = \frac{\text{上线后生产环境发现的缺陷数}}{\text{上线前所有测试阶段发现的缺陷数} + \text{上线后发现的缺陷数}}
$$

这是行业公认**最可信的质量信号**，因为它直接反映"我们花钱建的这整套测试体系挡住了多少本该漏出去的问题"。

| 基准 | 数字 | 来源 |
|------|:----:|------|
| 美国全行业平均 | 10–15% | Capers Jones 行业基线 |
| 高绩效团队目标 | < 2% | Google / Microsoft / ThoughtWorks |
| 典型改进案例 | 30%+ → 个位数 | ThoughtWorks 持续交付论文 |

**为什么比覆盖率、通过率更可信**：逃逸率是**结果指标**——它不关心你写了多少测试，只关心有多少问题真的跑到了用户那里。

### 0.4 测试工程化四要素

来自 ThoughtWorks《Continuous Delivery》和 Google《Software Engineering at Google》的共同底层要求：

| 要素 | 做法 | 反面教材 |
|------|------|----------|
| **用例可被检索、组合与复跑** | 按层打标签，与需求条目关联，定期清理失效用例 | 无标签的用例无法按风险选跑 |
| **数据可按场景重建** | 数据工厂构造，不依赖生产数据快照 | 手工导数无法复现失败 |
| **环境可由配置重建** | 环境即代码，中间件与外部依赖可替换 | AT&T 2010 年代：共享 dev 库导致 35% bug 是环境问题 |
| **结论可追溯** | 报告统一留存，能按提交与制品回溯当次执行了什么 | 门禁规则变更走评审，不允许临时注释掉检查来放行 |

Google 在此基础上提出 **hermetic testing（密封测试）**：测试必须在隔离、确定性、无共享状态的环境里运行——不靠共享数据库、不依赖外部 API、每次从同一初始快照起步。

### 0.5 门禁阻断 vs 人工判断

> **一条能被随时跳过的门禁，等于没有门禁。**

"跳过路径不是人工 override，而是修代码再走一遍"——这是 Netflix Kayenta 和 Facebook trunk-based 发布的共同点：

- **Netflix Kayenta 金丝雀发布**：新部署先给 1% 流量，15 分钟内比对新老版本上千个 metrics（延迟、错误率、CPU、尾延迟），综合得分低于 80 分**立即自动回滚**，工程师没有跳过按钮
- **Facebook dogfood**：主干变更每 15 分钟自动推一次，先喂给内部员工，员工版本出问题就阻止全员推送，没有"先推再说"的人工特权

**跳过路径经济学**：时间压力会替代问题——开发者在 deadline 前遇到门禁失败，只要有一个 skip 按钮，理性选择就是先让代码进主干、回头再补，久而久之门禁就退化成了"提醒"。

### 0.6 覆盖率的正确定位

Google《Software Engineering at Google》第 11 章明确：**覆盖率是投入参考，不是准出门禁**。

| 正确用法 | 错误用法 |
|----------|----------|
| 监控趋势突变（突然掉 10% = 有人删了测试或加了未覆盖的新代码） | 低于 X% 不许合并 |
| 标注高风险模块的投入优先级 | 把 80% 当成发布底线 |
| 看"覆盖了哪些关键分支" | 看"总覆盖率够不够" |

**80% 神话的起源**：一是 NIST 1970 年代 McCabe 环复杂度方法论里随手给的启发式，二是后来被误用的 Pareto 定律（80% 的缺陷在 20% 的代码里）。Google 内部数据：当覆盖率过了 70%，再往上拉每 10 个百分点，**投入和缺陷率下降之间的相关性几乎消失**——很多团队为了凑数字写了一堆 `assertEquals(true, true)` 式的无价值测试，反而拖慢了所有人。

### 0.7 Flaky Test 治理

> **重跑（retry）不是解决方案，它只是推迟爆炸。**

谷歌、Meta、Twitter 三家几乎一致的结论：

| 公司 | 策略 |
|------|------|
| **Google** | 自动检测（同代码跑 3 次不一致就标记 flaky）→ 自动隔离（从主 CI 挪到 quarantined 队列，继续跑但不阻断合并，记录 owner）→ 强制修复（每周 flaky 超过阈值拉进专项迭代；还搞过公司级 Flaky Test Fixit Week） |
| **Meta** | 在 Google 基础上加 Presubmit Rescue——ML 模型在 CI 失败瞬间预测"这个失败是 flaky 还是真回归"，只对疑似 flaky 的执行重跑，节省 CI 资源 |
| **Twitter（教训）** | 2014 年一度把所有 flaky 都改成 `@Ignore`，半年后"被忽略的测试"成了回归盲区，后来不得不清理整个 `@Ignore` 列表、逐个修复根因 |

---

## §1 分层定义

### 1.1 五层模型

| 层次 | 核心职责 | 执行速度 | 环境依赖 | 典型命名 | 理论依据 |
|------|----------|----------|----------|----------|----------|
| **L1 单元** | 核心逻辑、边界计算、纯方法行为 | 毫秒级 | 零 | `*UnitTest.java` | 金字塔底座，占 60–70% |
| **L2 集成（无中间件）** | Spring Context 装配、切面 weaving、Bean 协作 | 秒级 | 仅 Spring 容器 | `*IntegrationTCase.java` | 金字塔中间层 |
| **L3 集成（有中间件）** | MySQL/Redis/ZK 真连、事务、分布式锁 | 秒级 | 真中间件 | `*IntegrationTCase.java` | 金字塔中间层，L2 的加强版 |
| **L4 静态审计** | 硬编码密码、AspectJ pointcut、依赖漏洞 | 毫秒级 | 零 | `*AuditTest.java` | 纯防御性，零执行成本 |
| **L0 性能基准** | TPS、P95、容量上限 | 分钟级 | 视场景 | `*Benchmark*.java` | 非功能测试，独立生命周期 |

> L2 和 L3 同名（都是 `IntegrationTCase`），但执行方式不同——L2 本地 `mvn test` 就能跑，L3 必须起中间件栈。

### 1.2 新增代码的测试选择决策树

```mermaid
flowchart TD
    A[新增或修改类/方法] --> B{纯逻辑？<br>（计算、转换、算法）}
    B -->|是| L1[L1 单元测试<br>Mock 依赖<br>覆盖正常/边界/异常]
    B -->|否| C{有外部依赖？<br>MySQL/Redis/ZK/HTTP}
    C -->|是| L3[L3 IntegrationTCase<br>真连中间件<br>禁用 @MockBean @Component/@Aspect]
    C -->|否| D{有 Spring 容器？<br>@Component/@Aspect/@Configuration}
    D -->|是| L2[L2 IntegrationTCase<br>@SpringBootTest<br>切面触发断言]
    D -->|否| E{Controller 端点？}
    E -->|是| L2_L3[至少一个 L2/L3 覆盖主路径<br>可以 Mock Feign/MailSender<br>但不能 Mock @Component/@Aspect]
    E -->|否| L1_2[L1 UnitTest 即可]
```

### 1.3 每层的覆盖要求

> **只测正常路径的用例，等于没测。**

| 层次 | 强制覆盖 | 禁止遗漏 |
|------|----------|----------|
| **L1 单元** | 主路径 + 边界条件（空值、极值、超长、并发）+ 至少一个异常路径 | 只测 happy path |
| **L2 集成** | Spring Context 启动 + Controller/Service 主路径 + 异常路径 + 切面触发断言（如有 @Aspect） | Mock 掉 @Aspect 或 @Component |
| **L3 集成** | 主路径 + 边界 + 异常 + **权限**（未登录/越权/数据权限）+ 并发竞争（如有） | 硬编码中间件端口（3306/6379/2181） |
| **L4 静态** | 硬编码密码扫描 + AspectJ pointcut 存在性校验 + 依赖漏洞扫描 | 正则表达式必须覆盖所有模块 src/main/java |
| **L0 JMH** | 基线 + 容量 + 峰值三类分开设计 | 只有平均响应时间没有瓶颈定位 |

### 1.4 三层配置职责边界（环境隔离）

```mermaid
flowchart LR
    A[application.yml<br>通用参数<br>连接池/超时/序列化] -->|"不写 host/port"| B[application-dev.yml<br>dev-local<br>SwitchHosts 域名]
    A -->|"不写 host/port"| C[application-test.yml<br>空的<br>不写地址]
    C -->|"优先级最高"| D[run-integration.sh<br>动态生成 -D 参数<br>db.host/db.port/redis.host]
    D --> E[远程临时栈<br>MySQL 3307/Redis 6380]
    D --> F[本地 CI / Testcontainers]
    D --> G[准生产 192.168.31.161]
```

---

## §2 Mock 策略

### 2.1 规则矩阵

| 场景 | 允许 | 禁止 | 理论依据 |
|------|------|------|----------|
| L1 UnitTest 测 Service | `@Mock Dao` + `Mockito.when()` | `@MockBean Dao` | 不需要 Spring 容器，Mock 足够快 |
| L2 IntegrationTCase 测 Controller | `@SpringBootTest` + MockMvc | `@MockBean MyAspect` | 切面临时被替换 → 永远不会 weaving → 假绿 |
| L2 IntegrationTCase 测 Bean 协作 | 真 Bean | `@MockBean MyComponent` | 业务逻辑被替换 → 不验证真实协作关系 |
| L3 IntegrationTCase 测 SQL | 真连 MySQL/PG | `@MockBean Dao` | 不验证 SQL 正确性、事务行为、方言兼容性 |
| 外部 HTTP 依赖 | `@MockBean FeignClient` 或 WireMock | — | 不引入网络不确定性 |
| 异步消息 | `@MockBean MessagePublisher` 或 embedded broker | — | 除非专门测消息队列集成 |

### 2.2 切面触发断言三层加固

> @Aspect 切面是最容易被静默跳过的组件——单元测试 `new Bean()` 不触发 weaving，IntegrationTCase 如果 Mock 了切面类也跳过。

```mermaid
flowchart TB
    subgraph Layer1["Layer 1 静态审计（CI 自动跑，零成本）"]
        A[AspectJPointcutAuditTest] -->|正则提取 execution/@annotation 包路径| B{目标包存在？}
        B -->|否| FAIL[CI FAILURE<br>定位哪个切面错了]
        B -->|是| PASS[通过]
    end

    subgraph Layer2["Layer 2 可观测计数器（运行时）"]
        C["每个 @Aspect 加<br>public static final AtomicInteger INTERCEPT_COUNT"] --> D["around()/before() 入口 increment"]
    end

    subgraph Layer3["Layer 3 IntegrationTCase 断言"]
        E["@BeforeEach reset"] --> F[调用 Controller Bean / MockMvc]
        F --> G{"assertTrue<br>INTERCEPT_COUNT.get() >= 1"}
        G -->|切面被 weaving| PASS2[测试通过]
        G -->|切面没生效| FAIL2[测试失败<br>暴露静默失效]
    end

    Layer1 -.->|静态兜底| Layer2
    Layer2 -.->|运行时观测| Layer3
```

---

## §3 风险矩阵（缺口分析）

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

## §4 禁止事项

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

## §5 环境隔离标准

### 5.1 零残留集成测试栈

```mermaid
flowchart LR
    subgraph "run-integration.sh --module X"
        A[COMPOSE_PROJECT_NAME<br>example-test-*] --> B[按需启动中间件<br>MySQL/Redis/ZK]
        B --> C[零物理机 publish<br>仅内部网络通信]
        C --> D[named volume<br>测试结束 compose down -v]
    end
    
    D --> E[✅ 物理机零数据残留]
```

| 项目 | 要求 |
|------|------|
| COMPOSE_PROJECT_NAME | 统一前缀 `example-test-*`，隔离准生产栈 |
| 端口 | 零物理机 publish，仅 compose 内部网络通信 |
| 数据卷 | named volume + `docker compose down -v` 测试结束销毁 |
| 初始化 | run-integration.sh 按模块动态查找 SQL 文件，仅加载当前测试所需 |
| 报告 | 远程统一收集到 `/home/workspace/reports/<项目名>/<模块>/<时间戳>/` |

---

## §6 门禁体系

### 6.1 三级门禁阻断路径

```mermaid
flowchart TD
    subgraph 提交门禁
        A1[git commit 前] --> A2{L1 UnitTest 全过？<br>L4 静态审计通过？}
        A2 -->|否| BLOCK1[🚫 阻断 commit<br>开发就地修复]
        A2 -->|是| A3[commit 继续]
    end

    subgraph 合并门禁
        B1[PR 合入主分支] --> B2{L2/L3 IntegrationTCase 全过？<br>覆盖率报告生成？}
        B2 -->|否| BLOCK2[🚫 阻断合并<br>通知调用方]
        B2 -->|是| B3[PR 合并]
    end

    subgraph 发布门禁
        C1[准生产部署前] --> C2{全模块远程通过？<br>安全扫描无高风险？}
        C2 -->|否| BLOCK3[🚫 阻断发布<br>回到候选版本]
        C2 -->|是| C3[部署 + 灰度观测]
    end

    A3 --> B1 --> C1

    subgraph 跳过路径（严格禁止）
        X[🚫 -DskipITs=true commit] --> Y[🚫 注释掉测试断言] --> Z[🚫 @Disabled 不关联 issue]
        Z --> Q[🚨 门禁形同虚设<br>训练团队跳过]
    end
```

### 6.2 门禁不可跳过规则

| 场景 | 规范 |
|------|------|
| 临时 `@Disabled("issue-xxx flaky")` | 必须关联 issue 号 + 设定失效日期 + 超过 30 天没修复则阻塞 release |
| `-DskipITs=true` 跳过集成测试 | 只能本地开发调试用，commit 时不能带 |
| 临时注释掉测试断言 | **禁止**。要么修复要么 @Disabled + issue |
| CI 中用 `mvn -DfailIfNoTests=false` | **禁止**，本地调试才用 |

### 6.3 Flaky 治理流程

> 最危险的不是失败本身，而是训练团队习惯性重跑。

```mermaid
flowchart TD
    A[发现 flaky<br>同一代码 + 多次运行<br>结果不一致] --> B[记录 issue<br>标签 flaky<br>附重跑 3 次结果]
    B --> C{分类}
    C -->|环境 flaky<br>端口冲突/网络/时序| D[限期 7 天]
    C -->|逻辑 flaky<br>竞态/共享状态/隐式依赖| E[限期 3 天]
    D --> F{到期修复？}
    E --> F
    F -->|是| G[关闭 issue<br>根因修复]
    F -->|否| H[issue 标签变红<br>纳入月度质量 review<br>影响下轮迭代排期]
```

---

## §7 质量度量体系

> 指标看趋势与结构，不看单点数字，也不用于追责个人。

### 7.1 四个核心指标关系图

```mermaid
flowchart LR
    A[门禁拦截数] -->|判断门禁是否真的在跑| D[回归通过率]
    B[缺陷逃逸率] -->|直接反映测试是否守住准出| D
    C[自动化稳定性] -->|判断维护成本是否失控| D
    D --> E[质量结论<br>可信？]
    
    style D fill:#ff9,stroke:#333
    style E fill:#6f6,stroke:#333
```

| 指标 | 口径 | 用途 | 行业基准 |
|------|------|------|:--------:|
| **缺陷逃逸率** | 上线后发现的缺陷 ÷（上线前 + 上线后）总缺陷 × 100% | 判断测试是否守住准出 | < 2% 高绩效 / 10–15% 行业平均 |
| **回归通过率** | 门禁一次通过次数 ÷ 门禁总触发次数 × 100% | 判断用例与环境是否可信 | > 90% 健康 |
| **门禁拦截数** | 各层门禁拦下的问题数量 | 判断门禁是否真的在跑 | L2/L3 应占 80%+ |
| **自动化稳定性** | 排除环境原因后的重跑通过率 × 100% | 判断维护成本是否失控 | > 95% 稳定 |

### 7.2 覆盖率定位

> 覆盖率只作为投入参考，不作为准出依据。

| 正确 | 错误 |
|------|------|
| "这个模块覆盖率 30%，但三条路径都测到了" | "我们覆盖率 80%，质量很好" |
| "L2/L3 门禁拦截数占 80%，这两层最有效" | "覆盖率不够 50% 不能合入" |
| "覆盖率突然掉了 10%，有人加了未覆盖代码" | "把覆盖率拉到 80%" |

---

## 附录 A：全链路测试资产关系图

```mermaid
graph TB
    subgraph L0["L0 性能基准"]
        P1["JMeter / JMH<br>TPS / P95 / 容量上限"]
    end

    subgraph L1["L1 单元测试"]
        U1["UnitTest.java<br>@ExtendWith(MockitoExtension.class)<br>@Mock + new SUT()"]
    end

    subgraph L2["L2 集成（无中间件）"]
        I2["IntegrationTCase.java<br>@SpringBootTest<br>不 Mock @Component/@Aspect<br>INTERCEPT_COUNT 断言"]
    end

    subgraph L3["L3 集成（有中间件）"]
        I3["IntegrationTCase.java<br>run-integration.sh --module X<br>远程临时栈真连 MySQL/Redis/ZK"]
    end

    subgraph L4["L4 静态审计"]
        A1["AspectJPointcutAuditTest<br>正则提取包路径 + 存在性校验"]
        A2["ConfigHardcodedPasswordAuditTest<br>扫描 application-*.yml"]
    end

    P1 -.->|独立生命周期| I3
    U1 --->|Mock 依赖| I2
    I2 --->|Spring 容器 weaving| I3
    A1 -.->|静态兜底| I2
    A2 -.->|零成本| I3

    subgraph 门禁
        G1["提交门禁<br>L1 + L4"]
        G2["合并门禁<br>L2 + L3 + Jacoco"]
        G3["发布门禁<br>全模块远程 + SAST"]
    end

    G1 -->|阻断 commit| G2 -->|阻断合并| G3

    style L1 fill:#e8f5e9
    style L2 fill:#e3f2fd
    style L3 fill:#fce4ec
    style L4 fill:#fff3e0
    style L0 fill:#f3e5f5
    style G1 fill:#c8e6c9
    style G2 fill:#bbdefb
    style G3 fill:#f8bbd0
```

---

*规范版本：v2.0*  
*撰写日期：2026-12-07*  
*方法论：测试金字塔 + 风险矩阵 + 门禁分层 + 缺陷逃逸率  
行业依据：Mike Cohn 测试金字塔 / Google 软件工程 / Netflix Kayenta / ThoughtWorks 持续交付  
适用范围：Spring Boot 2.7 / JDK 8 项目*
