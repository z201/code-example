# SpringBoot-Lucene

## 说明
集成 Apache Lucene 全文检索引擎，使用 IKAnalyzer 中文分词器实现文章的索引增删改查和高亮搜索。支持多字段（title、content）查询、分页和关键词高亮显示，索引文件存储在本地磁盘。

## 核心类
| 类名 | 职责 |
|------|------|
| AppController | REST API：add 创建索引、list/{keyword} 搜索、del/{id} 删除 |
| ArticleVo | 文章实体（id/title/content/score） |
| AppApplication | 启动类 |

## 依赖中间件
- 无（索引存储在本地文件系统 ./analyzer/）

## 快速运行
```bash
mvn spring-boot:run -Pdev
# 调用 API
# curl http://localhost:8080/add        -- 创建随机索引
# curl http://localhost:8080/list/搜索词 -- 中文分词搜索+高亮
# curl http://localhost:8080/del/xxx    -- 删除索引
```

## 关键代码路径
- Controller: src/main/java/.../AppController.java（内含 addOrUpIndex/fullTextSearch/deleteIndex）
- 实体: src/main/java/.../ArticleVo.java
- 配置: src/main/resources/application.yml（analyzer.path）
