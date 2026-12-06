# Lucene + 响应式 HTTP + 邮件 + 基准测试 调研报告

> **文档类型**：场景报告 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Lucene · SpringBoot-WebClient · SpringBoot-Email · SpringBoot-JMH
> **SOP 配套**：无需中间件
> **可复现性**：✅

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| Lucene | Apache Lucene 全文检索引擎 | 本模块自建索引目录 |
| ik-analyzer | 中文分词器 | Lucene 默认对中文分词效果差，需额外配置 |
| Highlighter | Lucene 高亮组件 | 搜索结果关键词高亮 |
| WebClient | Spring WebFlux 响应式 HTTP 客户端 | 替代 RestTemplate |
| Reactor | Project Reactor 响应式库 | Mono/Flux 异步数据流 |
| JMH | Java Microbenchmark Harness | JVM 基准测试框架 |
| Thymeleaf | 服务器端模板引擎 | HTML 邮件模板渲染 |

---

## 二、执行摘要

### 2.1 一句话结论

四个模块都是**无中间件依赖的 SpringBoot + Java 技术组件演示**——Lucene 用 ik-analyzer 做中文全文检索，WebClient 演示响应式 HTTP 调用，Email 用 Thymeleaf 模板渲染 HTML 邮件，JMH 演示 JVM 基准测试。

### 2.2 关键洞察

1. **Lucene 的中文分词必须加 ik-analyzer**——默认 Lucene StandardAnalyzer 按字符分，中文会变成单字
2. **WebClient 非阻塞**——调用外部 API 时线程不阻塞，但需要响应式思维（Mono/Flux）
3. **JMH 不能在 SpringBoot 里直接加依赖跑**——本模块是集成示例，生产基准测试应该独立 Maven 项目
4. **Email 依赖 SMTP**——需要本地假 SMTP 服务器（如 MailHog）才能本地测试

---

## 三、各模块核心机制

### 3.1 Lucene（SpringBoot-Lucene）

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `AppController` | Controller | `add` 添加索引 / `search` 全文搜索 / `list/{keyWord}` 带高亮 / `del/{id}` 删除 |
| `ArticleVo` | VO | 文章实体（title / content 两个文本字段） |

**Maven 依赖**：

| 依赖 | scope | 用途 |
|------|-------|------|
| `lucene-core` | compile | 核心索引引擎 |
| `lucene-analyzers-common` | compile | 内置分词器 |
| `lucene-highlighter` | compile | 搜索高亮 |
| `lucene-queryparser` | compile | 查询语法解析 |
| `ik-analyzer` | compile | 中文分词 |

**HTTP 接口**：

| 路径 | 方法 | 功能 |
|------|------|------|
| `POST /add` | 添加索引 | 传入 ArticleVo 写入 Lucene 索引目录 |
| `GET /search` | 搜索 | 查询关键词，返回匹配列表 |
| `GET /list/{keyWord}` | 带高亮 | 搜索 + Highlighter 高亮关键词 |
| `GET /del/{id}` | 删除 | 按 id 删除索引 |

**关键**：Lucene 索引目录存在哪里？从代码看是 `Directory` API（可能是内存 RAMDirectory 或文件 FSDirectory）。

### 3.2 WebClient（SpringBoot-WebClient）

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `AppController` | Controller | `GET /`（调用外部 IP 查询 API）· `GET /{id}`（调 Mock 数据接口）· `GET /ip/info` |
| `UserVo` | VO | 用户实体 |

**Maven 依赖**：

| 依赖 | scope | 用途 |
|------|-------|------|
| `spring-boot-starter-webflux` | compile | WebClient + Reactor |
| `reactor-test` | test | Reactor 单元测试 |

**注意**：WebClient **需要外部服务**才能跑 L3——要么在 UnitTest 里 `@MockBean`，要么用 WireMock 起 mock server。

### 3.3 Email（SpringBoot-Email）

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `MailServiceI` / `MailServiceImpl` | Service | 发送邮件接口 + 实现 |
| `ThymeleafTemplateConfig` | Config | 模板引擎配置（HTML 邮件模板） |

**Maven 依赖**：

| 依赖 | scope | 用途 |
|------|-------|------|
| `spring-boot-starter-mail` | compile | JavaMail + SMTP |

### 3.4 JMH（SpringBoot-JMH）

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `AppApplication` | Main | SpringBoot 启动（JMH 基准测试在单元测试里定义） |

**Maven 依赖**：

| 依赖 | scope | 用途 |
|------|-------|------|
| `jmh-core` | compile | 基准测试核心 |
| `jmh-generator-annprocess` | compile | 注解处理器 |

---

## 四、选型矩阵

| 场景 | 推荐方案 | 对应模块 |
|------|----------|----------|
| 站内全文检索（商品/文章搜索） | Elasticsearch 生产、Lucene 调研 | Lucene |
| 响应式 HTTP 调用 | WebClient ✅ | WebClient |
| HTML 邮件通知 | Thymeleaf + spring-boot-starter-mail | Email |
| JVM 热点代码基准测试 | JMH ✅（建议独立项目） | JMH |

---

## 五、参考资料

- [Lucene 9.x 官方文档](https://lucene.apache.org/core/documentation.html)
- [Spring WebClient 官方文档](https://docs.spring.io/spring-framework/docs/current/reference/html/web-reactive.html#webflux-client)
- [JMH 官方](https://openjdk.org/projects/code-tools/jmh/)
- [ik-analyzer GitHub](https://github.com/infinilabs/analysis-ik)

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿（合并 4 个无中间件依赖模块） |
