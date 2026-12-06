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
| 跨目录引用 | `[run-integration.sh](https://github.com/z201/code-example/blob/main/test-env/scripts/run-integration.sh)` | ❌ `(../test-env/scripts/run-integration.sh)` |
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

### 3.2 图表规范

- **拓扑图**：纯文本或 Mermaid，禁止贴截图
- **流程图**：优先 Mermaid `flowchart` 或 `sequenceDiagram`
- **对比表**：所有横向对比用表格，维度 × 方案
- **结论标记**：✅ 通过 / ⚠️ 有条件 / ❌ 不可行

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
- [ ] **中间件启动命令**：引用 test-env/scripts/run-integration.sh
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
| 实验命令 / SOP | docs/*.md 引用 + test-env/scripts/run-integration.sh | 可执行脚本，文档里引用即可 |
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
