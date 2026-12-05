# SpringBoot-Blocking-Queue

## 说明
演示 Java 三种典型 BlockingQueue 在 Spring Boot 中的应用：ArrayBlockingQueue（有界数组队列）、LinkedBlockingQueue（链表队列）、PriorityBlockingQueue（优先级队列）。通过 @PostConstruct 在 Bean 初始化时启动消费线程，展示生产者-消费者模式下不同队列的行为差异。

## 核心类
| 类名 | 职责 |
|------|------|
| ArrayBlockingQueueManager | 有界数组队列，容量 1000，take() 阻塞消费 |
| LinkedBlockingQueueManager | 链表队列实现 |
| PriorityBlockingQueueManager | 优先级队列（BlockingDto 实现了 Comparable） |
| BlockingDto | 队列元素，id 字段用于优先级比较 |
| AppCommandLineRunner | CommandLineRunner，应用启动时生产测试数据 |

## 依赖中间件
- 无

## 快速运行
```bash
mvn spring-boot:run -Pdev
# 端口 80
# 观察启动日志中三个 Manager 的消费输出
# 运行测试
mvn test -Dtest=BlockingQueueTest -Pdev
```

## 关键代码路径
- Manager: src/main/java/.../ArrayBlockingQueueManager.java 等
- DTO: src/main/java/.../BlockingDto.java
- CommandLineRunner: src/main/java/.../AppCommandLineRunner.java
