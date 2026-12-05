# SpringBoot-WebClient

## 说明
演示 Spring WebFlux 响应式 WebClient 的用法。包含本地 REST 端点（Flux/Mono 返回）和远程 HTTP 调用（通过 WebClient 访问 https://myip.ipip.net/），展示 exchangeToMono 错误处理、订阅调度器和 doOnError/doFinally 回调。

## 核心类
| 类名 | 职责 |
|------|------|
| AppController | 提供本地 Flux/Mono REST 端点 + WebClient 远程调用示例 |
| UserVo | 用户实体 |
| AppApplication | 启动类（配置 WebClient Bean） |

## 依赖中间件
- 无（远程访问 myip.ipip.net，需外网）

## 快速运行
```bash
mvn spring-boot:run -Pdev
# 端口 9015，context-path: /webclient
# curl http://localhost:9015/webclient/list      -- Flux 批量返回
# curl http://localhost:9015/webclient/1          -- Mono 单个返回
# curl http://localhost:9015/webclient/ip/info    -- WebClient 远程调用
# 运行测试
mvn test -Pdev
```

## 关键代码路径
- Controller: src/main/java/.../AppController.java
- 测试: src/test/java/.../AppApplicationTest.java + AppApplicationMockTest.java
- 端口: 9015
