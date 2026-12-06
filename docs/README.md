# 预可研文档

> 本目录是项目 SOP 的**最终产出层**：每个 SpringBoot 技术场景 = 一份调研报告。
> 规范和具体文档分目录隔离，互不干扰。

---

## 目录结构

```
docs/
├── README.md                本文件（入口索引）
├── spec/                    规范层 — "怎么写"
│   ├── SPEC.md              文档规范本身
│   └── TEMPLATE.md          调研文档模板
└── reports/                 产出层 — "写了什么"
    ├── distributed-lock.md  分布式锁 4 方案横向对比
    └── ...                  后续场景报告
```

---

## 规范层

| 文件 | 说明 |
|------|------|
| [SPEC.md](spec/SPEC.md) | 文档规范本身：链接规则 / 理工科通用规范 / 可复现性要求 |
| [TEMPLATE.md](spec/TEMPLATE.md) | 调研文档模板：标准块 + 逻辑块，覆盖"场景报告"和"单模块调研"两种形态 |

---

## 产出层（场景报告）

| 场景 | 报告 | 覆盖模块 | 状态 |
|------|------|----------|------|
| **分布式锁**（4 方案横向对比） | [distributed-lock.md](reports/distributed-lock.md) | Distributed-Lock-Mysql / Redis / Zookeeper / Curator | ✅ 2026-12-06 |
| MyBatis 增强 | 📝 TODO | Mybatis-Audit / Batch / Explain / Snowflake / Dynamic-Data-Source | — |
| Redis 组件 | 📝 TODO | Redis-Bloom / Cache-Breakdown / Delayed-Queue / Geo / Scan / Redisson | — |
| 无中间件 SpringBoot 特性 | 📝 TODO | Aop-Log / Blocking-Queue / Email / JMH / Lucene / Mdc-Log / Scheduling-Tasks / WebClient | — |
| 混合场景 | 📝 TODO | Mysql-Redis | — |

---

## 使用说明

- **写新报告**：从 [TEMPLATE.md](spec/TEMPLATE.md) 复制 → 按 SPEC.md 规范填充 → 放到 reports/ 下 → 回到本文件加一行
- **更新已有报告**：直接改 reports/ 下的文件，末尾变更记录追加一条
- **规范迭代**：改 spec/ 下的文件，所有 reports/ 下的报告按新规范调整
- **链接规则**：仓库内文件一律用 GitHub 绝对地址，详细见 [SPEC.md §2](spec/SPEC.md)
