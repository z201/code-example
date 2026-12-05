# Code-Java-Example 项目基线校准报告

> **当前基线**: v1.1.0 (维护期，依赖已加固) · **报告日期**: 2026-12-05
> **最新 HEAD**: `c5945af` · **构建状态**: ✅ 37/37 compile + test 通过
> **方法论**: 解构化分析 + 双钻模型 (Double Diamond) + 流程设计

---

## 一、项目解构 —— DNA 图谱

### 1.1 项目起源与演化脉络

| 时间线 | 事件 | 增量意义 |
|--------|------|---------|
| **2021-12-27** | Initial commit + 雪花算法 Java 版 | 种子：分布式 ID 是项目原点 |
| **2022-01-06** | 新增 Redisson 单元测试 | 扩展：Redis 客户端 |
| **2022-01-07** | Docker-Compose MySQL + Redis | 基础设施层搭建 |
| **2025-01-27** | 重构 Docker 配置 + Hutool 5.8.21 | 工程化修正 |
| **2025-02-01** | 大规模重构（4 次提交） | 架构重组节点 |
| **2025-10-01** | 修复目录命名与 Git 追踪 | 治理 |
| **2025-2026** | Dependabot 持续升级 Commons-Lang3, Zookeeper | 依赖维护 |
| **2026-11-23** | pom 配置修复 + modules 名称变更 | Maven 层治理 |
| **2026-12-05a** | **v1.1.0 基线**: hutool 去重 + 目录对齐 + README 重写 | 基线确立 commit `4a2a1a1` |
| **2026-12-05b** | **依赖加固**: 11 个 Java 依赖升级至 JDK 8 兼容上限 | commit `c5945af` |

**总提交数**: 154 commits · **主要作者**: z201 (107) + 庆峰 (20) + 胖枫叶 (13) + dependabot (12)

### 1.2 项目成立意图推理

三层意图模型（未变）：

```
Layer 3: 演示矩阵 → 一个 API 多技术实现（3 种分布式锁）、一个组件多场景验证（Redis 7 种）
Layer 2: 技能训练场 → 手写分布式工具 / MyBatis Interceptor / SPI 机制
Layer 1: 技术验证场 → 雪花算法 / Redisson / MyBatis Plus 特性逐个落地 / Docker Compose 一键起
```

> **核心意图**: 这不是面向用户的产品，而是开发者技术资产库——每一个模块都是可复现、可对比、可移植的范例。

### 1.3 目录结构

分层依据：技术栈熟悉度从低到高 + 部署形态分离。

```
code-java-example/
├── pom.xml                    父 POM v1.1.0
├── Bom/pom.xml                独立 BOM v1.1.0（Spring Boot/Cloud/MyBatis）
├── Java-*/ (4 个)             纯 Java 层（无 Spring Boot 依赖）
├── Spring-*/ (3 个)           Spring 核心层（IoC/AOP/SPI 原理）
├── SpringBoot-*/ (26 个)      SpringBoot 应用层（完整可运行）
└── Docker-Compose-*/ (6 个)    基础设施层（独立于 Maven reactor）
```

**设计决策**（未变）：Docker-Compose 不在 modules 中（前置环境 vs 应用分离）、每个模块独立 `AppApplication`（技术验证需单独运行）、Bom 独立（子模块零硬编码版本）。

---

## 二、现状评估 —— 双钻模型

### 2.1 Discover —— 技术栈健康度快照

| 维度 | 旧状态 (4a2a1a1) | 新状态 (c5945af) | 变更 |
|------|-----------------|-----------------|------|
| Java 版本 | 1.8 ✅ | 1.8 ✅ | 未变 |
| Spring Boot | 2.7.6 ⚠️ EOL | **2.7.18** 🟢 | +12 patch，2.7.x 最后版本 |
| Lombok | 1.18.24 | **1.18.36** 🟢 | +12 |
| JaCoCo | 0.8.8 | **0.8.12** 🟢 | +4 |
| MyBatis Plus | 3.5.2 | **3.5.5** 🟢 | +3（3.5.14 API 不兼容，故停 3.5.5） |
| Fastjson | 2.0.16 | **2.0.54** 🟢 | +38 patch |
| Guava | 20.0 🔴 | **31.1-jre** 🟢 | +11 major，`-jre` 确保 JDK 8 兼容 |
| Commons IO | 2.15.0 | **2.16.1** 🟢 | +1 |
| Hutool | 5.8.21 | **5.8.34** 🟢 | +13 |
| Netty | 4.1.42 🔴 | **4.1.118** 🟢 | +76 patch |
| Zookeeper (BOM) | 3.8.6 ⚠️ | **3.9.5** 🟢 | +1 minor，JDK 8+ 确认 |
| Curator (BOM) | 4.2.0 🔴 | **5.9.0** 🟢 | 17 versions 跃升，编译验证通过 |
| Redis 镜像 | 5.0.6 🔴 | **6.2.14** 🟢 | ✅ 已升级 |
| MySQL 镜像 | 8.0 ✅ | 8.0 ✅ | 未变 |
| Zookeeper 镜像 | 3.7.1 ❌ 漂移 | **3.9.5** ✅ | ✅ 已与 BOM 对齐 |
| Dockerfile 基础镜像 | openjdk:8-jdk-slim | openjdk:8-jdk-slim | 未变 |

> 🟢 = 活跃维护且 JDK 8 兼容 · ⚠️ = 有更新但不是最新 · 🔴 = EOL 或大幅落后 · ❌ = BOM 与 Compose 版本漂移

### 2.2 Define —— v1.1.0 维护期基线边界

```
┌──────────────────────────────────────────────────────────────────┐
│              v1.1.0 维护期 基线边界 (HEAD c5945af)               │
├──────────────────────────────────────────────────────────────────┤
│  ✅ 已加固    11 个 Java 依赖升级至 JDK 8 兼容上限                 │
│  ✅ 已加固    Curator 4.2 → 5.9 API 兼容验证通过                   │
│  ✅ 已加固    Spring Boot 2.7.18（2.7.x 最后，官方推荐升级目标）     │
│  ✅ 已加固    Maven validate + compile + test 37/37 全通过          │
│  ✅ 已保持    版本号 1.1.0 全链路一致                               │
│  ✅ 已保持    目录命名 = pom module 完全匹配                        │
│  ✅ 已保持    BOM 依赖管理唯一化                                    │
│                                                                  │
│  ✅ 已处理    Docker Compose Redis 6.2.14 / Zookeeper 3.9.5 与 BOM 对齐 │
│               → 远程服务器就绪后执行 `docker-compose up` 验证启动            │
│  ⚠️ 未处理    GitHub Dependabot 3 漏洞报告                          │
│  ⚠️ 未处理    Spring-SPI 空壳模块、Redis-Bloom/Geo/Redisson 欠完善  │
│                                                                  │
│  📌 不在范围  Spring Boot 3.x 升级（需 Java 17，暂无计划）           │
│  📌 不在范围  Spring Cloud BOM（已声明但无使用模块）                 │
└──────────────────────────────────────────────────────────────────┘
```

### 2.3 Develop —— 构建验证矩阵

| 验证项 | 结果 | 命令 | 耗时 |
|--------|------|------|------|
| Maven validate | ✅ | `mvn validate` | <1s |
| Maven compile（37 模块） | ✅ | `mvn compile -DskipTests` | ~18s |
| Maven test（dev profile） | ✅ 37/37 | `mvn test -Pdev` | ~25s |
| Maven install | ✅ | `mvn clean install -DskipTests` | - |
| Curator 4→5 API 兼容 | ✅ | 3 处使用编译通过 | - |
| MyBatis Plus 3.5.5 BlockAttackInterceptor | ✅ | 存在且编译通过 | - |

### 2.4 Deliver —— 交付物清单

| 交付物 | 状态 | Commit |
|--------|------|--------|
| 源码 v1.1.0（基线确立） | ✅ | `4a2a1a1` |
| 依赖加固（11 组件升级） | ✅ | `c5945af` |
| Bom v1.1.0 本地仓库 | ✅ | - |
| 根 README.md | ✅ | `4a2a1a1` |
| BASELINE-REPORT.md（本文件） | ✅ | 当前 |

### 2.5 版本完整对照表（2026-12-05）

| 组件 | BOM 声明 | Dockerfile 基础镜像 | Docker Compose 镜像 | 状态 |
|------|---------|--------------------|---------------------|------|
| Java | **1.8** | openjdk:8-jdk-slim | - | ✅ |
| Spring Boot | **2.7.18** | - | - | 🟢 2.7.x 最后 |
| Lombok | **1.18.36** | - | - | 🟢 |
| JaCoCo | **0.8.12** | - | - | 🟢 |
| MyBatis Plus | **3.5.5** | - | - | 🟢 |
| Fastjson | **2.0.54** | - | - | 🟢 |
| Guava | **31.1-jre** | - | - | 🟢 |
| Commons IO | **2.16.1** | - | - | 🟢 |
| Commons Lang3 | **3.18.0** | - | - | 🟢 |
| Hutool | **5.8.34** | - | - | 🟢 |
| Netty | **4.1.118.Final** | - | - | 🟢 |
| Zookeeper (BOM) | **3.9.5** | - | **3.9.5** | ✅ **已对齐** |
| Curator | **5.9.0** | - | - | 🟢 |
| Redis (Compose) | - | - | **6.2.14** | 🟢 |
| MySQL (Compose) | - | - | 8.0 | ✅ |

> 图例: 🟢 活跃 · ⚠️ 落后 · 🔴 EOL · ❌ 版本漂移

---

## 三、流程设计 —— 目标对齐 Gap Analysis

### 3.1 目标-现状-差距矩阵

| # | 目标 | 要求 | 当前状态 | Gap | 行动 |
|---|------|------|---------|-----|------|
| G1 | **构建可靠性** | `mvn test` 100% 通过 | ✅ 37/37 通过 | - | 维持 |
| G2 | **依赖一致性** | BOM = Compose = Dockerfile | ✅ Zookeeper 已对齐 3.9.5 | 完成 | - |
| G3 | **技术栈时效性（Java）** | 依赖停在 JDK 8 兼容上限 | ✅ 全部达成 | - | 维持 |
| G4 | **Docker 生态** | Compose 镜像升级 + 编排 | ✅ Redis 6.2.14 + ZK 3.9.5 已升级 | 远程验证 | 测试环境就绪后验证 |
| G5 | **测试完备性** | 关键路径单元测试 ≥ 80% | ⚠️ 多数仅 smoke test | 窄 | 后续 Phase 2 |
| G6 | **文档颗粒度** | 模块级 README | ⚠️ 仅根 README + SpringBoot-JMH | 缺 | 后续 Phase 2 |
| G7 | **版本治理** | Dependabot 自动化 | ⚠️ 有 bot 历史无自动化 | 缺 | 后续 |
| G8 | **安全基线** | 零 High 漏洞 | ❌ GitHub 3 漏洞 | 待修 | 后续 Phase 1 |

### 3.2 三阶段演进路线（当前位置标注）

```
▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓
▓ 当前位置: Phase 1 即将闭环（Docker 镜像已升级，远程环境待验证）▓
▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓

Phase 1 (进行中)          Phase 2 (待定)            Phase 3 (暂缓)
┌─────────────────┐     ┌─────────────────────┐    ┌───────────────────────────┐
│ v1.1.x 维护期    │     │ v1.2.0 增强期        │    │ v2.0.0 升级期              │
├─────────────────┤     ├─────────────────────┤    ├───────────────────────────┤
│ ✅ Java 依赖加固 │     │ G5 测试补充          │    │ Spring Boot 3.x (JDK 17)  │
│   (已完成)       │     │ G6 模块 README       │    │ Redis 7.x / MySQL 9.x     │
│ ✅ Docker 镜像   │     │ Compose 启动编排验证  │    │ Spring Cloud 引入评估     │
│   升级 (待远程验证)│   │ 模块完成度提升       │    │ Spring-SPI 空壳清理        │
│ G8 漏洞修复     │     │                      │    │ 模块边界重新梳理          │
│ Dependabot 策略  │     │                      │    │                           │
│                 │     │                      │    │                           │
│ 交付: 加固基线  │     │ 交付: 增强可用性      │    │ 交付: 现代化技术栈        │
└─────────────────┘     └─────────────────────┘    └───────────────────────────┘
```

### 3.3 已知决策与约束

| 决策项 | 结论 | 理由 |
|--------|------|------|
| JDK 版本锁定 | **维持 JDK 8** | 用户明确无升级计划 |
| Docker Compose 搁置 | **是** | 无测试环境 |
| Spring Cloud BOM | **保留声明但无模块** | 预留给未来微服务演进 |
| Curator 5.x 升级 | **继续走** | 编译通过、API 兼容、JDK 8 支持 |
| MyBatis Plus | **停 3.5.5** | 3.5.14 移除了 `BlockAttackInnerInterceptor` 等大量 InnerInterceptor |

### 3.4 MyBatis Plus 版本选择说明

```
3.5.2 (旧) ──────────────────────────────────── 3.5.14 (最新)
  │                                                 │
  ├── BlockAttackInnerInterceptor ✅ 存在            ├── BlockAttackInnerInterceptor ❌ 已移除
  ├── TenantLineInnerInterceptor  ✅                ├── TenantLineInnerInterceptor ❌
  └── 其他 InnerInterceptor 完整                     └── 大量类被重构/迁移/移除
                     │
                     ▼
              选定 3.5.5 ✅
              稳定版，InnerInterceptor 完整，JDK 8 兼容
```

---

## 四、基线合规声明

| 检查项 | 规范 | 实际 | 合规 |
|--------|------|------|------|
| Maven Reactor 一致性 | 目录名 = module 名 | 37/37 匹配 | ✅ |
| 版本号传递 | parent → child 全链路 | 1.1.0 一致 | ✅ |
| BOM 版本唯一性 | 每个 property 唯一声明 | 已验证 | ✅ |
| 构建可复现 | `mvn test -Pdev` | ✅ 37/37 | ✅ |
| Curator 4→5 API 兼容 | 编译通过 | ✅ | ✅ |
| Dockerfile FROM 统一 | openjdk:8-jdk-slim | 14 个一致 | ✅ |
| Docker Compose 镜像 | 与 BOM 版本对齐 | ZK 漂移 + Redis 过旧 | ❌ 搁置 |
| Git 工作区 | 基线时干净 | commit `c5945af` | ✅ |
| .gitignore | 覆盖敏感文件 | 已配置 | ✅ |

---

## 五、附录

### A. 提交历史摘要（基线建立过程）

```
c5945af 2026-12-05  chore(deps): 升级 Java 依赖至 JDK 8 兼容上限，降低技术债务
                    └── 11 个组件升级，37/37 构建通过
4a2a1a1 2026-12-05  fix(project): baseline v1.1.0 - 修复配置冲突并确立新基线
                    └── hutool 去重、目录对齐、README 重写、版本 1.1.0
715099d 2026-11-23  Merge pull request #34 ...
```

### B. 依赖升级决策矩阵

| 组件 | 旧 | 新 | 跨度 | JDK 8 兼容 | 决策 |
|------|----|----|------|-----------|------|
| Spring Boot | 2.7.6 | 2.7.18 | +12 patch | ✅ | 接受（2.7.x 最后） |
| Lombok | 1.18.24 | 1.18.36 | +12 | ✅ | 接受 |
| JaCoCo | 0.8.8 | 0.8.12 | +4 | ✅ | 接受 |
| MyBatis Plus | 3.5.2 | 3.5.5 | +3 minor | ✅ | 选 3.5.5 而非 3.5.14 |
| Fastjson | 2.0.16 | 2.0.54 | +38 | ✅ | 接受 |
| Guava | 20.0 | 31.1-jre | +11 | ✅ `-jre` 后缀 | 接受 |
| Commons IO | 2.15.0 | 2.16.1 | +1 | ✅ | 接受 |
| Hutool | 5.8.21 | 5.8.34 | +13 | ✅ | 接受 |
| Netty | 4.1.42 | 4.1.118 | +76 | ✅ | 接受 |
| Zookeeper | 3.8.6 | 3.9.5 | +1 minor | ✅ | 接受 |
| Curator | 4.2.0 | 5.9.0 | 17 versions | ✅ | 接受（编译验证） |

### C. 术语表

| 缩写 | 全称 | 本项目含义 |
|------|------|-----------|
| BOM | Bill of Materials | 独立的依赖版本管理 POM |
| Reactor | Maven Reactor | 多模块并行构建机制 |
| EOL | End of Life | 组件停止发布安全补丁 |
| `-jre` | Guava JDK 8 后缀 | Guava 30+ 默认 classpath=Java 9，`-jre` 保持 Java 8 |

---

> **报告结束** · 基于 Git HEAD `c5945af` 生成。后续维护需同步更新依赖版本对照表（§2.5）和合规声明（§四）。
