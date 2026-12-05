# Spring-Programming-Model

## 说明
深入演示 Spring IoC 容器的核心编程模型，覆盖 Bean 定义（XML/注解/@Import）、集合注入、延迟依赖查找（@Lazy + ObjectProvider）、Bean 初始化扩展点（InitializingBean、@PostConstruct）以及 SPI 风格的 ServiceLoaderFactoryBean。帮助理解 Spring 容器的底层注册、依赖注入和生命周期。

## 核心类
| 类名 | 职责 |
|------|------|
| IocContainer | 演示 @Bean 与 @Component 混合注册 |
| IocImportContainer | 演示 @Import 导入配置类 |
| InjectionBean / SuperInjectionBean | 构造器注入/字段注入示例 |
| DelayLookup / AnnotationDelayLookup | ObjectProvider + @Lazy 延迟查找 |
| InitFactory / DefaultInitFactory | 自定义 Bean 初始化工厂 |
| InitBeanFactory | 工厂 Bean 示例 |
| ServiceLoaderFactoryBeanConfig | SPI + FactoryBean 桥接配置 |

## 依赖中间件
- 无（纯 Spring 5.3.6，不依赖 Spring Boot）

## 快速运行
```bash
# 运行所有测试（8 个测试类覆盖容器、注入、查找、初始化）
mvn test -Pdev
# 单独运行 IoC 容器测试
mvn test -Dtest=IocContainerTest -Pdev
```

## 关键代码路径
- 容器: src/main/java/.../container/IocContainer.java
- 注入: src/main/java/.../injection/
- 延迟查找: src/main/java/.../lookup/
- 初始化: src/main/java/.../initialization/
