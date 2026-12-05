# Java-Netty-Learning

## 说明
Netty 自定义协议学习项目，实现了完整的编解码链路。包括协议头定义、客户端/服务端 Frame 编解码器、协议处理器、基于 CountDownLatch 的同步 Future 以及 JSON 工具类，帮助理解 Netty ChannelPipeline 的工作机制。

## 核心类
| 类名 | 职责 |
|------|------|
| ProtocolHeader | 协议头常量（Magic number、sign/type/status 枚举） |
| MessageHolder | 消息载体，sign/type/status/body/channel |
| SyncFuture | 单例同步 Future，基于 CountDownLatch 实现请求-响应同步等待 |
| ClientProtocolEncoder/Decoder | 客户端协议编解码 |
| ProtocolEncoder/Decoder | 通用编解码器 |
| ServerIdleCheckHandler | 服务端空闲检测 Handler |

## 依赖中间件
- 无（纯 Netty，未依赖外部中间件）

## 快速运行
```bash
# 运行单元测试（覆盖 MessageHolder、SyncFuture、JsonUtil）
mvn test -Dtest=NettyLearningTest -Pdev
```

## 关键代码路径
- 协议: src/main/java/.../protocol/MessageHolder.java
- SyncFuture: src/main/java/.../SyncFuture.java
- 编解码: src/main/java/.../server/codec/
- 测试: src/test/java/.../NettyLearningTest.java
