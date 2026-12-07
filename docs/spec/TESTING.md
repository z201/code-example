# 测试规范（Java / Spring Boot 专属版）

> **状态**：正式规范，Git 追踪
> **版本**：v4.0（v3.0 通用规范 → Java / Spring Boot 2.7 专属落地）
> **适用范围**：Java 后端项目（JDK 8+ · Spring Boot 2.x）
> **关联调研**：`.workspace/TEST_CODE_AUDIT.md`（全量 89 文件扫描）
> **关联实践**：`.workspace/TESTING_PRACTICE.md`（code-example 专属落地快照）

---

## 方法论（v3.0 理论层，保持不变）

测试体系设计遵循四条并行线：**资产可检索** → **数据可重建** → **环境可复现** → **结论可追溯**。

| 工具 | 作用 | 应用章节 |
|------|------|----------|
| 测试金字塔 | 分配单元、集成、E2E 比例 | §1 分层定义 |
| 风险矩阵 | 决定测试深度与优先级 | §3 风险分析方法论 |
| 门禁分层 | 提交/合并/发布三级阻断 | §6 门禁体系 |
| 缺陷逃逸率 / 回归通过率 | 判断质量结论是否可信 | §7 度量口径 |

---

## §0 理论基础（v3.0 原文，跨技术栈通用）

> 本章集中记录行业公认的测试工程化原则，每条来自公开文献或 Google / Meta / ThoughtWorks 等公司的工程实践。规范正文（§1–§7）的每条规则都能在本章找到依据。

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
| **P0 必须深测** | 高 | 高 | 探索性测试 + 多组数据变体 + 与利益相关者评审 |
| **P1 高影响低概率** | 低 | 高 | 针对性回归 + 明确自动回滚机制 |
| **P2 高频低影响** | 高 | 低 | 完整单测覆盖 + 定期清理冗余用例 |
| **P3 低风险边缘** | 低 | 低 | 静态扫描 + 少量冒烟 |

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
| **Twitter（教训）** | 2014 年一度把所有 flaky 都改成 Ignore，半年后"被忽略的测试"成了回归盲区，后来不得不清理整个 Ignore 列表、逐个修复根因 |

---

## §1 分层定义（Java / Spring Boot 专属 · 重写 v3.0）

### 1.1 五层模型 + Java 命名契约

| 层次 | Spring Boot 专属命名 | 执行器 | 环境依赖 | 基类 | 项目数量基准 |
|------|----------------------|--------|----------|------|:----:|
| **L1 单元** | `*UnitTest.java` | surefire | 零 | — | 36 |
| **L2 容器** | `*ContainerTCase.java` | failsafe | 仅 Spring Context | `BaseContainerTCase` | 11 |
| **L3 中间件** | `*MiddlewareTCase.java` | run-integration.sh | 真中间件 | `BaseMiddlewareTCase` | 19 |
| **L4 静态审计** | `*AuditTest.java` | surefire | 零 | — | 2 |
| **L0 Benchmark** | `*Benchmark*.java` | 手动 JMH | 视场景 | — | 6 |

> **命名契约是自动门禁**：failsafe `<includes>` 只匹配 `*ContainerTCase.java` + `*MiddlewareTCase.java`，任何 IntegrationTCase / ITest 旧命名都会被 failsafe 静默跳过（failsafe 默认 failIfNoTests=true）。

### 1.2 新增代码测试选择决策树（Java 版）

```mermaid
flowchart TD
    A[新增或修改类/方法] --> B{纯逻辑？无 Spring 注解}
    B -->|是| L1[L1 UnitTest @ExtendWith MockitoExtension]
    B -->|否| C{有 @Repository / DAO}
    C -->|是| L3[L3 MiddlewareTCase 真连 MySQL/PG]
    C -->|否| D{有 @Service / @Component + 外部调用}
    D -->|是| L2[L2 ContainerTCase 容器启动]
    D -->|否| E{有 @RestController / @Controller}
    E -->|是| L2_MockMvc[L2 + MockMvc HTTP 断言]
    E -->|否| F{有 @Aspect / @Interceptor}
    F -->|是| L2_Aop[L2 + INTERCEPT_COUNT >= 1]
    F -->|否| L1_2[L1 UnitTest 即可]
```

### 1.3 每层覆盖要求（Java 专属补充）

| 层次 | Java 强制覆盖 | Spring Boot 禁止遗漏 |
|------|--------------|----------------------|
| **L1 单元** | 主路径 + null 边界 + 异常路径 | 不能只测 happy path，不能用 `assertTrue(true)` 式无价值断言 |
| **L2 容器** | contextLoads + 主路径 + 横切触发断言（如有 @Aspect） | **禁止** `@MockBean` Mock `@Aspect` / `@Component`（切面被替换 → `INTERCEPT_COUNT` 永远 0） |
| **L3 中间件** | 主路径 + 异常回滚 + 并发竞争（分布式锁类） | **禁止**硬编码中间件 host/port/密码；**禁止**手动 `new MyAspect()` 不触发 weaving |
| **L4 静态** | @Aspect pointcut 包路径真实存在 + application-*.yml 零硬编码密码 | 正则必须覆盖全部 `src/main/java` |
| **L0 Benchmark** | 基线 + 容量 + 峰值分开 | 只有平均值没有瓶颈定位 |

### 1.4 三层配置职责边界（v3.0 原文，通用）

```mermaid
flowchart LR
    A[通用配置 连接池/超时/序列化 不写中间件地址] --> B[dev-local SwitchHosts 域名映射]
    A --> C[test profile 不写地址]
    C --> D[run-integration.sh -D 动态注入 优先级最高]
    D --> E[远程临时栈]
    D --> F[本地 CI / Testcontainers]
    D --> G[准生产环境]
```

---

## §2 Mock 策略（Java / Spring Boot 专属 · 重写 v3.0）

### 2.1 Java Mock 三栏规则矩阵

| 场景 | 允许 | 禁止 | 具体做法 |
|------|------|------|----------|
| **L1 UnitTest 测 Service 纯逻辑** | ✅ `@ExtendWith(MockitoExtension.class)` + `@Mock` | ❌ `@SpringBootTest` 启容器 | `Mockito.when(dao.findById(1L)).thenReturn(entity)` |
| **L1 UnitTest 测 HTTP 返回值解析** | ✅ `@MockBean`（容器级，单 bean） | ❌ `@MockBean` 掉整个 @Component | `@SpringBootTest` + `@MockBean RestTemplate` |
| **L2 ContainerTCase 测 Controller** | ✅ 容器启动 + `MockMvc.perform(get("/").andExpect(status().isOk()))` | ❌ `@MockBean` Mock @Aspect / @Component | 真实 @Aspect weaving，走 Spring AOP 代理 |
| **L2 ContainerTCase 测 @Aspect** | ✅ 真实 Bean + `INTERCEPT_COUNT >= 1` 断言 | ❌ Mock @Aspect 本身 | Controller 方法带 @MonitorAnnotation → 切面自动触发 |
| **L3 MiddlewareTCase 测 SQL/事务** | ✅ 真连 MySQL/PG/Redis | ❌ Mock DAO / Mock JdbcTemplate | Spring Boot DataSource 自动装配 |
| **L3 MiddlewareTCase 测分布式锁** | ✅ 10/100 线程 `CountDownLatch` 并发 | ❌ Mock RedisTemplate / Lock 对象 | 真实 Redis Lock 竞争，验证 success=1 fail=99 |

### 2.2 Spring Boot 横切逻辑三层加固（Java 实现，v3.0 原文加具体代码）

> 横切逻辑（`@Aspect` / `HandlerInterceptor` / `OncePerRequestFilter`）是最容易被静默跳过的组件——单元测试 `new MyAspect()` 不触发 weaving，`@MockBean MyAspect` 也跳过。

**Layer 1 静态审计**（已有，Java-Junit 模块）：
```java
// AspectJPointcutAuditTest.java
@Test
void pointcut包路径必须存在() throws IOException {
    // 扫描所有 @Aspect，正则提取 execution/@annotation 的包路径
    // 剥离通配符后验证在 src/main/java 下真实存在
}
```

**Layer 2 可观测计数器**（3 个 @Aspect 已加）：
```java
@Aspect
@Component
public class MonitorAnnotationAspect {
    public static final AtomicInteger INTERCEPT_COUNT = new AtomicInteger(0);
    @Around("execution(* cn.z201.example.spring.aop.log..*.*(..))")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        INTERCEPT_COUNT.incrementAndGet();  // 入口 increment
        return pjp.proceed();
    }
}
```

**Layer 3 L2 ContainerTCase 断言**（已覆盖 3 个有 @Aspect 的模块）：
```java
@SpringBootTest
class SpringBootAopLogContainerTCase extends BaseContainerTCase {
    @Autowired AppApplicationController controller;
    @BeforeEach void reset() { MonitorAnnotationAspect.INTERCEPT_COUNT.set(0); }
    @Test void aspect应触发() {
        controller.index();
        assertTrue(MonitorAnnotationAspect.INTERCEPT_COUNT.get() >= 1);
    }
}
```

---

## §3 风险分析方法论（v3.0 原文，通用）

### 3.1 风险矩阵通用公式

```
风险优先级 RPN = 发生概率 P × 影响严重度 I × 可探测性 D
```

| 风险层级 | 概率 P | 影响 I | 测试深度 |
|----------|:------:|:------:|----------|
| **P0 必须深测** | 高 | 高 | 探索性测试 + 多组数据变体 + 与利益相关者评审 |
| **P1 高影响低概率** | 低 | 高 | 针对性回归 + 明确自动回滚机制 |
| **P2 高频低影响** | 高 | 低 | 完整单测覆盖 + 定期清理冗余用例 |
| **P3 低风险边缘** | 低 | 低 | 静态扫描 + 少量冒烟 |

### 3.2 优先级判断原则

- **P0**：一行配置就能修，但不修会直接导致测试被静默跳过或无法被观测
- **P1**：需要统一规则但不引入新技术
- **P2**：需要建立流程但技术栈已有
- **P3**：需要引入新基础设施或决策层拍板

> **项目具体风险矩阵（含 code-example 专属缺口清单）** 见 `.workspace/TESTING_PRACTICE.md` §6。

---

## §4 禁止事项（Java / Spring Boot 专属 · 重写 v3.0）

| 禁止 | 为什么 | 正确做法 |
|------|--------|----------|
| `UnitTest 用 new MyAspect() 验证切面` | `@Aspect` 不 weaving，永远不执行 → 假绿 | **L2 ContainerTCase + INTERCEPT_COUNT 断言** |
| `ContainerTCase 用 @MockBean Mock @Aspect` | 切面被替换，`INTERCEPT_COUNT` 永远 0 → 假绿 | 真实 Bean + Spring AOP weaving |
| `MiddlewareTCase 用 @MockBean Mock @Component 业务类` | 业务逻辑被替换，不验证真实协作 | 真实 Bean + @SpringBootTest |
| `MiddlewareTCase 硬编码中间件 host/port/密码` | 环境切换时全部失效 + 安全风险 | `run-integration.sh -D` 动态注入，优先级最高 |
| `MiddlewareTCase 手写 DELETE FROM` （**17/19 当前有**） | 跨文件重复、序列重置不一致、PG/MySQL 方言不同 | **Data Factory 统一 `clear()`** 或 `@Transactional` 回滚 |
| `Redis/Zookeeper 模块加 @Transactional` | 无 DataSource，Bean 创建失败 | 只有 MySQL/PG 模块加 `@Transactional` |
| `忽略 AbstractMiddlewareHealthCheck` | 每个 MiddlewareTCase 自己写 TCP 门禁，重复 17 次 | **继承 `BaseMiddlewareTCase` 后调 `checkMiddlewareAvailability()`** |
| `class 不继承基类` | 每个文件重复 `@ExtendWith(SpringExtension.class)` + `@SpringBootTest` | **MiddlewareTCase → BaseMiddlewareTCase** / **ContainerTCase → BaseContainerTCase** |
| 注释掉测试来让构建通过 | 训练团队习惯性跳过 → 门禁形同虚设 | 发现 flaky → 记录 issue → 限期修复 |
| IntegrationTCase / ITest 旧命名 | failsafe 静默跳过 → `failIfNoTests=true` 阻断 | 统一 `*MiddlewareTCase.java` / `*ContainerTCase.java` |

---

## §5 环境隔离通用原则（v3.0 原文加 Java 项目具体实现）

### 5.1 零残留集成测试栈

```mermaid
flowchart LR
    subgraph "run-integration.sh 启动"
        A[COMPOSE_PROJECT_NAME=example-test-*] --> B[按需启动中间件 --profile mysql/redis/zookeeper]
        B --> C[零物理机端口 publish 仅内部网络容器名通信]
        C --> D[测试结束 docker compose down -v 数据也销毁]
    end
    D --> E[物理机零残留]
```

| 项目 | Java 项目实现 |
|------|--------------|
| 项目名前缀 | `example-test-{module}` |
| 端口 | MySQL 3307 / Redis 6380 / ZK 2182（临时栈），零物理机 publish |
| 数据卷 | named volume + `docker compose down -v` 零残留 |
| 初始化数据 | 按 `--module` 动态加载 `infra/middleware/mysql/init/{db}.sql` |
| 报告 | `/home/workspace/reports/code-example/{module}/{timestamp}/` |

---

## §6 门禁体系（v3.0 原文，通用）

### 6.1 三级门禁阻断路径

```mermaid
flowchart TD
    subgraph 提交门禁
        A1[commit 前] --> A2{L1 UnitTest 全过 L4 静态审计通过}
        A2 -->|否| BLOCK1[阻断 commit 开发就地修复]
        A2 -->|是| A3[commit 继续]
    end

    subgraph 合并门禁
        B1[PR 合入主分支] --> B2{L2/L3 ContainerTCase + MiddlewareTCase 全过 覆盖率报告生成}
        B2 -->|否| BLOCK2[阻断合并]
        B2 -->|是| B3[PR 合并]
    end

    subgraph 发布门禁
        C1[部署前] --> C2{全模块远程通过 安全扫描无高风险}
        C2 -->|否| BLOCK3[阻断发布]
        C2 -->|是| C3[部署 + 灰度观测]
    end

    A3 --> B1 --> C1

    subgraph 跳过路径 严格禁止
        X["跳过集成测试 commit"] --> Y[注释掉测试断言] --> Z["临时禁用不关联 issue"]
        Z --> Q[门禁形同虚设 训练团队跳过]
    end
```

### 6.2 门禁不可跳过规则（Java / Spring Boot 参数）

| 场景 | Maven 参数 | Java 注解 | 禁止 |
|------|-----------|----------|------|
| 临时禁用测试 | — | `@Disabled("issue-xxx flaky")` | 必须关联 issue + 失效日期 |
| 跳过集成测试 | `-DskipITs=true`（**只能本地调试**） | — | commit 时不能带 |
| CI 中禁用 failsafe | `-Dfailsafe.failIfNoTests=false` | — | **禁止**，本地调试才用 |
| Maven failsafe 默认跳过 | `failIfNoTests=true` | — | 写了测试但命名错 → BUILD FAILURE |
| 临时注释断言 | — | **禁止** | 要么修复要么 @Disabled + issue |

### 6.3 Flaky 治理流程（v3.0 原文，通用）

> 最危险的不是失败本身，而是训练团队习惯性重跑。

```mermaid
flowchart TD
    A[发现 flaky 同一代码多次运行结果不一致] --> B[记录 issue 标签 flaky 附重跑 3 次结果]
    B --> C{分类}
    C -->|环境 flaky 端口冲突/网络/时序| D[限期 7 天]
    C -->|逻辑 flaky 竞态/共享状态/隐式依赖| E[限期 3 天]
    D --> F{到期修复？}
    E --> F
    F -->|是| G[关闭 issue 根因修复]
    F -->|否| H[issue 标签变红 纳入月度质量 review 影响下轮迭代排期]
```

---

## §7 质量度量体系（v3.0 原文，通用）

> 指标看趋势与结构，不看单点数字，也不用于追责个人。

### 7.1 四个核心指标

| 指标 | 口径 | 用途 | 行业基准 |
|------|------|------|:--------:|
| **缺陷逃逸率** | 上线后 ÷（上线前 + 上线后）× 100% | 判断测试是否守住准出 | < 2% 高绩效 / 10–15% 行业平均 |
| **回归通过率** | 门禁一次通过 ÷ 总触发次数 × 100% | 判断用例与环境是否可信 | > 90% 健康 |
| **门禁拦截数** | 各层拦下的问题数量 | 判断门禁是否真的在跑 | L2/L3 应占 80%+ |
| **自动化稳定性** | 排除环境后的重跑通过率 × 100% | 判断维护成本是否失控 | > 95% 稳定 |

### 7.2 覆盖率定位（v3.0 原文，通用）

> 覆盖率只作为投入参考，不作为准出依据。

| 正确 | 错误 |
|------|------|
| "这个模块覆盖率 30%，但三条路径都测到了" | "我们覆盖率 80%，质量很好" |
| "L2/L3 门禁拦截数占 80%，这两层最有效" | "覆盖率不够 50% 不能合入" |
| "覆盖率突然掉了 10%，有人加了未覆盖代码" | "把覆盖率拉到 80%" |

---

## §8 用例设计方法论（🆕 Java / Spring Boot 专属）

### 8.1 GWT（Given-When-Then）断言模板

```java
@Test
@DisplayName("GIVEN 10 条审计日志 WHEN 按 event_type=DELETE 查询 THEN 返回 3 条")
void given10Logs_whenQueryByEventType_thenReturn3() {
    // GIVEN — 用 Data Factory 构造测试数据
    auditLogFactory.insert("DELETE", "item-1");
    auditLogFactory.insert("DELETE", "item-2");
    auditLogFactory.insert("DELETE", "item-3");
    auditLogFactory.insert("SELECT", "item-4");
    auditLogFactory.insert("UPDATE", "item-5");
    // ... 共 10 条

    // WHEN — 执行被测方法
    long deleteCount = auditLogDao.selectCount(
        new QueryWrapper<BizAuditLog>().eq("event_type", "DELETE"));

    // THEN — 断言结果
    assertEquals(3, deleteCount, "DELETE 类型应为 3 条");
}
```

### 8.2 断言深度四档（强制分层）

| 档 | 断言内容 | 适用层 | 反例 |
|----|---------|:------:|------|
| **D1 存在性** | `assertNotNull()` / `assertTrue()` 单字段 | 不得单独用 | ❌ `assertTrue( result != null )` |
| **D2 值匹配** | `assertEquals(expected, actual)` 全字段 | L1 主路径 | ✅ `assertEquals("INSERT", found.getEventType())` |
| **D3 数量/集合** | assertEquals 计数 + forEach 逐字段 | L2/L3 批量 | ✅ 批量 insert 后 count=10 |
| **D4 副作用** | `INTERCEPT_COUNT >= 1` / `verify(dao).findById(1L)` | L2/L3 横切/Mock | ✅ 防 @Aspect 静默失效 |

### 8.3 命名规范（Given-When-Then 动词结构）

```
{Given条件}_{When动作}_then{Then结果}
```

| 正确 | 错误 |
|------|------|
| `givenEmptyList_whenInsert_thenPersistSuccess` | `test1` / `testInsert` / `shouldWork` |
| `given10Threads_whenLockRace_thenOnlyOneSucceeds` | `testLock` |
| `givenMalformedJson_whenParse_thenThrowException` | `testException` |

---

## §9 数据生命周期规范（🆕 Java / Spring Boot 专属）

### 9.1 三层隔离策略（按优先级）

```
优先级 1：@Transactional + ROLLBACK（MySQL/PG 模块，零侵入）
  ↓ 不适用（无 DataSource）
优先级 2：Data Factory.clear() + @BeforeEach（所有模块）
  ↓ 不适用（Redis/ZK 非事务型）
优先级 3：手动清理（Redis DEL / ZK deleteNode / JdbcTemplate DELETE）
```

### 9.2 MySQL/PG 模块：@Transactional + Data Factory

```java
// ✅ 推荐
@Transactional
@SpringBootTest(classes = AppApplication.class, webEnvironment = WebEnvironment.NONE)
class MybatisBatchMiddlewareTCase extends BaseMiddlewareTCase {
    @Autowired BatchDataFactory batchFactory;

    @BeforeEach void setup() {
        batchFactory.clear();      // 先清空
        batchFactory.insert(10);   // 插入 10 条测试数据
    }

    @Test void ...() {
        // @Transactional 自动在测试方法结束时回滚
        // 不需要手动 DELETE
    }
}
```

### 9.3 Redis/Zookeeper 模块：Data Factory.clear() 显式清理

```java
// ✅ 推荐（不能 @Transactional——无 DataSource）
@SpringBootTest(classes = AppApplication.class, webEnvironment = WebEnvironment.NONE)
class RedisBloomMiddlewareTCase extends BaseMiddlewareTCase {
    @Autowired StringRedisTemplate redis;

    @BeforeEach void cleanup() {
        redis.delete("bloom:test:*");  // 必须显式清理
    }
}
```

### 9.4 禁止事项

| 禁止 | 原因 |
|------|------|
| 测试间残留共享数据 | Data Factory 不清理 → 测试结果依赖执行顺序 → flaky |
| 手写 `jdbcTemplate.execute("DELETE FROM xxx")` | 跨文件重复、PG/MySQL 自增序列重置不同 |
| 依赖 init SQL 中的静态数据 | init SQL 按 `--module` 动态加载，不是每次都执行 |

---

*规范版本：v4.0*  
*撰写日期：2026-12-08*  
*v3.0 → v4.0 变更：理论层（§0/§3/§6/§7）保持通用；落地层（§1/§2/§4/§5）Java/Spring Boot 专属重写；新增 §8 用例设计方法论 + §9 数据生命周期规范*  
*方法论：测试金字塔 + 风险矩阵 + 门禁分层 + 缺陷逃逸率  
行业依据：Mike Cohn 测试金字塔 / Google 软件工程 / Netflix Kayenta / ThoughtWorks 持续交付  
适用范围：Java / Spring Boot 2.x + JUnit 5 + Mockito 项目*
