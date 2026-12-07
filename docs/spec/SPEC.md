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

#### 3.2.1 本项目可用的 Mermaid 图类型

| 图类型 | Mermaid 关键字 | 适用场景 | 使用优先级 |
|--------|----------------|----------|:----------:|
| **流程图** | `flowchart` | 决策树、执行流程、分支判断 | ⭐⭐⭐ 首选 |
| **时序图** | `sequenceDiagram` | 组件交互、API 调用、消息传递 | ⭐⭐⭐ 首选 |
| **类图** | `classDiagram` | 模块依赖、类关系、接口契约 | ⭐⭐ 推荐 |
| **甘特图** | `gantt` | 项目排期、迭代计划 | ⭐⭐ 推荐 |
| **状态图** | `stateDiagram-v2` | 状态机、生命周期 | ⭐ 辅助 |
| **ER 图** | `erDiagram` | 数据库表结构、实体关系 | ⭐ 辅助 |
| **饼图** | `pie` | 覆盖率分布、指标占比 | ⭐ 辅助 |
| **C4 图** | `c4Context` / `c4Container` | 系统架构、部署拓扑 | ⭐ 辅助 |

#### 3.2.2 约定

| 项 | 约定 |
|----|------|
| **方向** | `flowchart` 默认 `TD`（自上而下）；横向流程用 `LR` |
| **节点文本** | 简洁中文，不用英文缩写（除了领域术语如 SQL / API / JMH） |
| **连线** | 实线 `-->` 表示直接依赖；虚线 `-.->` 表示间接/兜底关系 |
| **颜色** | 用 `classDef` 统一定义语义色：通过 ✅ 绿、阻断 🚫 红、参考 🟡 黄、说明 🔵 蓝 |
| **代码块位置** | 图示紧跟在引用它的段落之后，不集中放文末 |
| **标题** | 图示**上方**一行文字说明"这张图是什么"，不写在 mermaid 代码块里 |

#### 3.2.3 颜色语义（classDef 模板）

```mermaid
%% 项目统一的 classDef 模板，复制到每个图里复用
classDef pass fill:#c8e6c9,stroke:#2e7d32,color:#000     %% 通过/成功 绿
classDef block fill:#ffcdd2,stroke:#c62828,color:#000    %% 阻断/失败 红
classDef ref fill:#fff9c4,stroke:#f57f17,color:#000      %% 参考/警告 黄
classDef info fill:#bbdefb,stroke:#1565c0,color:#000     %% 说明/提示 蓝
classDef layer fill:#f3e5f5,stroke:#6a1b9a,color:#000   %% 分层区域 紫
```

#### 3.2.4 示例：决策树（flowchart TD）

> 新增代码应该补什么测试？从顶层问题逐层分支：

```mermaid
flowchart TD
    A[新增或修改类/方法] --> B{纯逻辑？}
    B -->|是| L1["L1 单元测试<br>Mock 依赖<br>覆盖正常/边界/异常"]
    B -->|否| C{有外部依赖？<br>MySQL/Redis/ZK/HTTP}
    C -->|是| L3["L3 IntegrationTCase<br>真连中间件<br>禁用 @MockBean @Component/@Aspect"]
    C -->|否| D{有 Spring 容器？<br>@Component/@Aspect}
    D -->|是| L2["L2 IntegrationTCase<br>@SpringBootTest<br>切面触发断言"]
    D -->|否| L1_2[L1 UnitTest 即可]
    E -->|是| L2_L3["至少一个 L2/L3 覆盖主路径<br>可以 Mock Feign/MailSender"]
    E -->|否| L1_2

    A --> E{Controller 端点？}
    L1 --> PASS("✅ 金字塔底座 60-70%")
    L2 --> PASS2("✅ 金字塔中间层")
    L3 --> PASS3("✅ 金字塔中间层")

    classDef pass fill:#c8e6c9,stroke:#2e7d32,color:#000
    class L1,L2,L3,L1_2,L2_L3 pass
    classDef info fill:#bbdefb,stroke:#1565c0,color:#000
    class A,B,C,D,E info
```

#### 3.2.5 示例：分层关系图（graph TB + classDef）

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

    U1 --->|Mock 依赖| I2
    I2 --->|Spring 容器 weaving| I3
    P1 -.->|独立生命周期| I3
    A1 -.->|静态兜底| I2
    A2 -.->|零成本| I3

    class L1 fill:#e8f5e9,stroke:#388e3c
    class L2 fill:#e3f2fd,stroke:#1976d2
    class L3 fill:#fce4ec,stroke:#c2185b
    class L4 fill:#fff3e0,stroke:#f57c00
    class L0 fill:#f3e5f5,stroke:#7b1fa2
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
