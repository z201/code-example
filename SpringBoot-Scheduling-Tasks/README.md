# SpringBoot-Scheduling-Tasks

## 说明
演示 Spring @Scheduled 定时任务的四种调度方式：fixedDelay（完成后 N 毫秒执行）、fixedRate（开始后 N 毫秒执行）、initialDelay + fixedRate（延迟首执行 + 固定频率）、cron 表达式。通过启动日志观察各任务执行间隔差异。

## 核心类
| 类名 | 职责 |
|------|------|
| ScheduleTasks | 四个 @Scheduled 方法，分别演示不同调度策略 |
| AppApplication | 启动类（需 @EnableScheduling） |

## 依赖中间件
- 无

## 快速运行
```bash
mvn spring-boot:run -Pdev
# 观察控制台输出:
# fixedDelay   — 方法执行完成后 60s 再执行
# fixedRate    — 方法开始后 60s 执行（不等待完成）
# initialDelay — 启动后 180s 首次，之后每 5s 执行
# cron         — 每分钟第 0 秒执行
```

## 关键代码路径
- 定时任务: src/main/java/.../ScheduleTasks.java
- 启动类: src/main/java/.../AppApplication.java
