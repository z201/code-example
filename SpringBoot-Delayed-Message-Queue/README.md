# SpringBoot-Delayed-Message-Queue

## 说明
基于 JDK java.util.concurrent.DelayQueue 实现的延迟消息队列。OrderBo 订单包装为 ItemDelayedI（实现 Delayed 接口），设置 1 分钟超时，通过 @PostConstruct 启动线程 take() 阻塞消费到期任务。适用于订单超时自动取消场景，无需外部中间件。

## 核心类
| 类名 | 职责 |
|------|------|
| DelayOrderImpl | 延迟队列核心实现，@PostConstruct 启动消费线程 |
| DelayOrderI | 延迟队列接口（addToDelayQueue/removeToOrderDelayQueue/all） |
| ItemDelayedI | 实现 Delayed 接口，基于 expire 时间戳判断到期 |
| OrderBo | 订单业务对象（id/createTime/orderDeadlineTime） |
| AppController | REST API：add/{id} 添加、list 查看、del/{id} 移除 |

## 依赖中间件
- 无（纯 JDK DelayQueue，不依赖 Redis/RabbitMQ）

## 快速运行
```bash
mvn spring-boot:run -Pdev
# 端口 9016
# curl http://localhost:9016/add/1001     — 添加 1 分钟后到期的订单
# curl http://localhost:9016/list          — 查看队列中所有订单
# 观察启动 1 分钟后的日志输出: "处理超时订单 1001"
# 运行测试
mvn test -Dtest=DelayedMessageQueueTest -Pdev
```

## 关键代码路径
- Impl: src/main/java/.../DelayOrderImpl.java
- Delayed 元素: src/main/java/.../ItemDelayedI.java
- Controller: src/main/java/.../AppController.java
- 端口: 9016
