# 文档规范

> 本文件定义 docs/ 下所有文档的格式、内容、链接、可复现性要求。
> 任何新文档必须遵循本规范；已有文档迭代时补齐合规项。

---

## 1. 文档类型

| 类型 | 示例 | 适用场景 | 模板 |
|------|------|----------|------|
| **场景报告** | distributed-lock.md | 一个技术命题下 N 个模块横向对比 | [TEMPLATE.md](https://github.com/z201/code-example/blob/main/TEMPLATE.md) 多模块形态 |
| **单模块调研** | mybatis-batch.md | 一个模块深挖，无同场景可对比 | [TEMPLATE.md](https://github.com/z201/code-example/blob/main/TEMPLATE.md) 单模块形态 |
| **规范文档** | 本文件 | 定义规则、约定、流程 | 自由结构（无模板） |

---

## 2. 链接规则（强制执行）

**仓库地址常量**：本仓库 `https://github.com/z201/code-example`，默认指向 `main` 分支。

| 规则 | 正确写法 | 错误写法 |
|------|----------|----------|
| 仓库内文件一律用 GitHub 绝对地址 | `[distributed-lock.md](https://github.com/z201/code-example/blob/main/docs/reports/distributed-lock.md)` | ❌ `file:///Users/.../distributed-lock.md` / ❌ `(distributed-lock.md)` |
| 跨目录引用 | `[run-integration.sh](https://github.com/z201/code-example/blob/main/infra/scripts/run-integration.sh)` | ❌ `(../infra/scripts/run-integration.sh)` |
| 同文档锚点 | `[背景与动机](#31-命题定义)` | — 锚点仍用相对 |
| .workspace/ 下的文件 | **禁止引用**（不进 Git，他人 clone 后不存在） | ❌ `[.workspace/BASELINE.md](https://github.com/z201/code-example/blob/main/...)` |
| 外部链接（行业文章） | `[Martin Kleppmann](https://martin.kleppmann.com/...)` | 允许，用完整 URL |

**为什么**：相对路径在 GitHub 网站上能跳，但在 GitHub Pages、导出的 PDF、或其他 Markdown 渲染器里行为不一致。绝对地址最保险——任何人、任何场景下都能正确跳转。本地开发时如果觉得长，可以在编辑器里开 Markdown 预览（VS Code 原生支持）。

---

## 3. 理工科文档规范

### 3.1 术语表必填

文档头必须有"术语表"一节，首次出现的领域概念必须在此定义。跨文档复用同一术语表。

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| IntegrationTCase | failsafe 插件执行的集成测试 | 本文档统一缩写为 IT |
| Curator | Apache Curator Framework | Zookeeper 分布式客户端 |

### 3.2 图示规范（Mermaid）

**统一工具**：Mermaid 语法。Trae CN / VS Code / GitHub / GitLab / Notion / Obsidian 等主流 IDE 和 Markdown 渲染器**原生支持**，`.md` 文件里写 ` ```mermaid ` 代码块即可渲染成图示，无需额外插件。

**绝对禁止**：截图、Visio 导出图片、draw.io PNG/SVG 直接嵌入——这些无法 diff、无法 review、与代码脱节。

#### 3.2.1 可用图类型（仅限 4 种）

| 图类型 | Mermaid 关键字 | 适用场景 |
|--------|----------------|----------|
| **流程图** | `flowchart` | 决策树、执行流程、分支判断 |
| **时序图** | `sequenceDiagram` | 组件交互、API 调用、消息传递 |
| **甘特图** | `gantt` | 项目排期、迭代计划 |
| **C4 图** | `c4Context` / `c4Container` | 系统架构、部署拓扑 |

> 其他 Mermaid 图类型（classDiagram / stateDiagram / erDiagram / pie 等）不使用。类关系用 flowchart 的 subgraph 表达，状态机用 flowchart 表达。

#### 3.2.2 通用约定

| 项 | 约定 |
|----|------|
| **方向** | `flowchart` 默认 `TD`（自上而下）；横向流程用 `LR` |
| **节点文本** | 简洁中文，不用英文缩写（除了领域术语如 SQL / API / JMH） |
| **连线** | 实线 `-->` 直接依赖；虚线 `-.->` 间接/兜底 |
| **颜色** | 用 `classDef` 统一定义语义色 |
| **代码块位置** | 图示紧跟引用它的段落之后，不集中放文末 |
| **标题** | 图示**上方**一行文字说明"这张图是什么" |

#### 3.2.3 颜色语义（classDef 模板）

> 每个 flowchart 可复制以下 5 行，按需引用 `class` 给节点上色。

```mermaid
classDef pass fill:#c8e6c9,stroke:#2e7d32,color:#000     %% 通过/成功 绿
classDef block fill:#ffcdd2,stroke:#c62828,color:#000    %% 阻断/失败 红
classDef ref fill:#fff9c4,stroke:#f57f17,color:#000      %% 参考/警告 黄
classDef info fill:#bbdefb,stroke:#1565c0,color:#000     %% 说明/提示 蓝
classDef layer fill:#f3e5f5,stroke:#6a1b9a,color:#000   %% 分层区域 紫
```

#### 3.2.4 案例 1：流程图（flowchart TD）

> **场景**：新增代码决策树——根据依赖深度决定 L1/L2/L3 测试归属。

```mermaid
flowchart TD
    A[新增或修改类/方法] --> B{纯逻辑？}
    B -->|是| L1["L1 单元测试<br>Mock 依赖<br>覆盖正常/边界/异常"]
    B -->|否| C{有外部依赖？<br>MySQL/Redis/ZK/HTTP}
    C -->|是| L3["L3 IntegrationTCase<br>真连中间件<br>禁用 @MockBean @Component/@Aspect"]
    C -->|否| D{有 Spring 容器？<br>@Component/@Aspect}
    D -->|是| L2["L2 IntegrationTCase<br>@SpringBootTest<br>切面触发断言"]
    D -->|否| E{Controller 端点？}
    E -->|是| L2_L3["至少一个 L2/L3 覆盖主路径<br>可以 Mock Feign/MailSender"]
    E -->|否| L1_2[L1 UnitTest 即可]

    classDef pass fill:#c8e6c9,stroke:#2e7d32,color:#000
    class L1,L2,L3,L1_2,L2_L3 pass
    classDef info fill:#bbdefb,stroke:#1565c0,color:#000
    class A,B,C,D,E info
```

#### 3.2.5 案例 2：时序图（sequenceDiagram）

> **场景**：AspectJ 三层加固验证——MockMvc 调用 Controller → Service 方法 → @Aspect weaving → INTERCEPT_COUNT increment。

```mermaid
sequenceDiagram
    participant TC as IntegrationTCase
    participant MVC as MockMvc
    participant Ctrl as Controller Bean
    participant Svc as Service Bean
    participant Aspect as @Aspect<br>INTERCEPT_COUNT

    TC->>MVC: GET /api/log/audit?event=LOGIN
    MVC->>Ctrl: index() 方法调用
    activate Ctrl
    Ctrl->>Aspect: around() 切入点触发
    activate Aspect
    Note over Aspect: INTERCEPT_COUNT++<br>记录执行时间
    Aspect->>Svc: 继续执行原方法
    Ctrl->>Svc: createLog(log)
    activate Svc
    Svc->>Svc: 业务逻辑
    deactivate Svc
    Aspect-->>Ctrl: 返回 around() 结果
    deactivate Aspect
    Ctrl-->>MVC: ResponseEntity 200
    deactivate Ctrl
    MVC-->>TC: Response body JSON
    TC->>TC: assertTrue(INTERCEPT_COUNT.get() >= 1)
```

#### 3.2.6 案例 3：甘特图（gantt）

> **场景**：测试规范 Phase B/C 后续迭代排期。

```mermaid
gantt
    title 测试规范后续迭代（2026 Q1）
    dateFormat  YYYY-MM-DD
    axisFormat  %m-%d

    section Phase B 文档化
    发布 TESTING.md 到 docs/spec         :done, 2026-12-07, 1d
    实践快照迁移到 docs/spec/           :done, 2026-12-07, 1d
    各模块 README 引用规范链接           :crit, 2026-12-15, 3d

    section Phase C 基础设施工具
    GitHub Actions / Jenkinsfile         :active, 2026-12-20, 10d
    Testcontainers 替换部分 docker compose      :2027-01-05, 7d
    Spring-Programming-Model XML bean 路径修复  :2027-01-10, 2d

    section Phase D 增强
    JMeter 性能基线 + Prometheus + Grafana     :milestone, 2027-02-01, 5d
    OWASP ZAP SAST 扫描                        :2027-02-10, 3d
    run-integration.sh shellcheck 清理         :2027-02-15, 2d
```

#### 3.2.7 案例 4：C4 图（c4Context + c4Container）

> **场景**：code-example 部署拓扑——开发者本地 / 远程准生产 / GitHub Actions CI 的三环境隔离。

```mermaid
%% C4 Context：系统全景
C4Context
    title code-example 测试拓扑（系统上下文）
    Person(dev, "开发者")
    Person(tester, "QA / SRE")
    System(ce, "code-example", "33 模块 Spring Boot 示例项目")
    System_Ext(gha, "GitHub Actions", "CI/CD（待接入）")
    System_Ext(dockerh, "Docker Hub", "镜像拉取")
    SystemDbExt(mysqlh, "远程 MySQL", "192.168.31.161")
    SystemDbExt(redish, "远程 Redis", "192.168.31.161")
    SystemDbExt(zkh, "远程 Zookeeper", "192.168.31.161")

    Rel(dev, ce, "本地 mvn test")
    Rel(dev, gh, "push 代码到 GitHub")
    Rel(gha, ce, "集成测试流水线（待接入）")
    Rel(ce, dockerh, "拉取中间件镜像")
    Rel(ce, mysqlh, "run-integration.sh 临时栈真连")
    Rel(ce, redish, "run-integration.sh 临时栈真连")
    Rel(ce, zkh, "run-integration.sh 临时栈真连")
    Rel(tester, ce, "准生产验收")

%% C4 Container：系统内部结构
C4Container
    title code-example 容器视角（内部组件）
    Person(dev, "开发者")
    Person(tester, "QA / SRE")

    System_Boundary(local, "本地开发") {
        Container(mvn, "Maven 构建", "mvn verify", "UnitTest + Jacoco")
        Container(docker, "Docker Compose", "infra/compose/base.yaml", "临时中间件栈")
    }

    System_Boundary(remote, "远程准生产 192.168.31.161") {
        Container(compose, "Docker Compose", "infra/override/staging.yaml", "MySQL + Redis + ZK 准生产栈")
        Container(run, "run-integration.sh", "infra/scripts/", "临时栈集成测试 runner")
    }

    Rel(dev, mvn, "mvn test")
    Rel(dev, run, "远程 SSH 执行")
    Rel(mvn, docker, "按需启动")
    Rel(run, compose, "远程 compose 启停")
    Rel(tester, compose, "准生产验收")

    UpdateContainerBoundaryText(c1b1)
    UpdateContainerBoundaryText(c1b2)
    UpdateLayoutConfig($c4ShapeInRow="3", $c4BoundaryInRow="1")
```

### 3.3 代码引用

- 不贴大段业务代码（超过 10 行一律不放）
- 需要引用组件时只列**类名 + 职责**
- 命令行可以贴（这是 SOP 可复现的一部分）
- 需要代码片段时用 3~5 行说明原理的最小片段

### 3.4 金字塔总分总结构

```
第 1 节：执行摘要（读完这一节就能做决策）
第 2~N 节：展开（支撑摘要的分析和证据）
最后一节：选型矩阵 / 结论（呼应摘要）
```

**禁止**：上来就堆代码或堆命令，不给总结。

---

## 4. 可复现性要求

> 文档的最高标准是"别人拿着这份文档，从零开始能复现实验结果"。

### 4.1 必须具备的可复现性元素

- [ ] **环境要求**：JDK / Maven / Docker 版本（引用根 pom.xml）
- [ ] **中间件启动命令**：引用 infra/scripts/run-integration.sh
- [ ] **编译验证命令**：`mvn -pl <module> failsafe:integration-test -Pintegration-test`
- [ ] **预期结果**：IntegrationTCase 通过数 / 总数、BUILD SUCCESS
- [ ] **报告位置**：failsafe-reports 的物理路径

### 4.2 禁止

- ❌ 只描述现象不给出复现命令的文档
- ❌ 依赖隐含前置条件但没写出来的文档
- ❌ 引用本地绝对路径的 SOP 命令
- ❌ "看代码就行"式的调研（必须把代码里的决策显性化）

---

## 5. 内容与代码的分离原则

| 内容 | 位置 | 说明 |
|------|------|------|
| 命题定义 / 选型结论 | docs/*.md | 调研过程的显性化输出 |
| 实验命令 / SOP | docs/*.md 引用 + infra/scripts/run-integration.sh | 可执行脚本，文档里引用即可 |
| 踩坑记录 / 技术栈版本 | .workspace/BASELINE.md | 基线配置统一管理 |
| 业务组件实现 | SpringBoot-*/src/ | 代码仓库本身 |

**原则**：调研文档"写为什么和选什么"，代码"写怎么做"。文档不重复代码的细节，代码里不编码调研结论。

---

## 6. 目录结构

```
docs/
├── SPEC.md                 本文档（规范本身）
├── TEMPLATE.md             调研文档模板
├── README.md               场景索引
└── distributed-lock.md     场景报告示例
```

---

## 7. 版本与迭代

- 每份文档末尾有**变更记录表**
- 新发现 / 新方案 → 直接更新现有报告，追加一行变更记录
- 不创建 v1/v2 多版本文件覆盖
