# 预可研文档索引

> docs/ 是项目 SOP 的**最终产出层**：每个 SpringBoot 技术场景 = 一份报告。
> 从 TEMPLATE.md 模板复制，按"一个场景一个 md"原则填充。
> 已完成的场景在下方打 ✅。

---

## 调研报告

| 场景 | 报告 | 覆盖模块 | 状态 |
|------|------|----------|------|
| **分布式锁**（4 种方案横向对比） | [distributed-lock.md](https://github.com/z201/code-example/blob/main/distributed-lock.md) | Distributed-Lock-Mysql / Redis / Zookeeper / Curator | ✅ 2026-12-06 |
| MyBatis 增强 | 📝 TODO | Mybatis-Audit / Batch / Explain / Snowflake / Dynamic-Data-Source | — |
| Redis 组件 | 📝 TODO | Redis-Bloom / Cache-Breakdown / Delayed-Queue / Geo / Scan / Redisson | — |
| 无中间件 SpringBoot 特性 | 📝 TODO | Aop-Log / Blocking-Queue / Email / JMH / Lucene / Mdc-Log / Scheduling-Tasks / WebClient | — |
| 混合场景 | 📝 TODO | Mysql-Redis | — |

---

## 模板

- [TEMPLATE.md](https://github.com/z201/code-example/blob/main/TEMPLATE.md) — 调研文档模板（标准块 + 逻辑块）
- [SPEC.md](https://github.com/z201/code-example/blob/main/SPEC.md) — 文档规范本身（链接规则 + 可复现性 + 理工科通用规范）

---

## 场景划分原则

| 原则 | 说明 |
|------|------|
| 一个场景 = 一个 md | 同一命题下的多个模块合并到一份报告横向对比 |
| 金字塔总分总 | 先给选型结论 → 展开各方案 → 总结 trade-off |
| 可迭代更新 | 每份报告末尾有变更记录表 |

---

## 使用说明

- 新增场景调研：从 TEMPLATE.md 复制 → 填充 → 回到本文件加一行
- 已有报告更新：直接改，末尾变更记录追加一条
- 不要重复 SOP 命令（已在 test-env/scripts/run-integration.sh 统一管理）
- 不要贴大段代码（组件名 + 职责即可）
