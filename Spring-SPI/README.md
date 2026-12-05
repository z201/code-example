# Spring-SPI

## 说明
对比演示 Java 原生 SPI 与 Spring Boot SPI 自动装配机制。父模块聚合 Jdk-SPI 和 SpringBoot-SPI 两个子模块，通过 SpeakSPIService 接口和 SpeakChinese/English/German 三种实现，分别展示 ServiceLoader 发现机制和 spring.factories / AutoConfiguration 装配流程。

## 核心类
| 类名 | 职责 |
|------|------|
| SpeakSPIService | SPI 接口定义（echo()） |
| SpeakChinese/English/German | 三种语言实现 |
| LanguageTypeTool | JDK SPI ServiceLoader 工具类 |
| SpeakSPIServiceConfig | Spring Boot SPI 自动装配配置 |

## 依赖中间件
- 无

## 快速运行
```bash
# 运行 JDK SPI 测试
cd Jdk-SPI && mvn test -Pdev
# 运行 Spring Boot SPI 测试
cd SpringBoot-SPI && mvn test -Pdev
```

## 关键代码路径
- JDK SPI: Jdk-SPI/src/main/java/.../spi/
- Spring Boot SPI: SpringBoot-SPI/src/main/java/.../spi/
- 服务声明: Jdk-SPI/src/main/resources/META-INF/services/
