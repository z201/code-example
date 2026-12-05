# Java-Junit

## 说明
演示 JUnit 5 的核心特性，包括基础断言、参数化测试、测试套件、全局超时扩展等。模块不含 Spring 依赖，完全基于纯 Java 展示 JUnit 5 的各种测试写法。

## 核心类
| 类名 | 职责 |
|------|------|
| AssertUnitTest | 断言方法 assertEquals/assertTrue/assertThrows 的用法 |
| CalculateUnitTest | 简单计算器的单元测试，@Test 注解 |
| ParameterUnitTest | 参数化测试，@ParameterizedTest + @CsvSource |
| GlobalTimeoutUnitTest | 全局超时控制，自定义 Extension |
| SuiteIntegrationTCase | 测试套件 @SelectClasses 组合运行 |
| GlobalTimeoutExtension | 自定义 Extension，实现全局超时逻辑 |

## 依赖中间件
- 无

## 快速运行
```bash
# 运行所有测试
mvn test -Pdev
# 单独运行参数化测试
mvn test -Dtest=ParameterUnitTest -Pdev
```

## 关键代码路径
- 源码: src/test/java/cn/z201/example/junit/
- Mock 工具: src/test/java/cn/z201/example/junit/tool/
