# Spring-Aop-Annotation

## 说明
基于 Spring AOP + AspectJ 自定义注解切面的最小示例。定义 @AnnotationAop 注解，LogsAspect 通过 @Before/@AfterThrowing 拦截标注了该注解的 Controller 方法，打印方法名、参数和注解值，演示注解式 AOP 的 pointcut 与 advice 组合。

## 核心类
| 类名 | 职责 |
|------|------|
| AnnotationAop | 自定义注解，标记需切面增强的方法 |
| LogsAspect | AspectJ 切面，@Pointcut + @Before + @AfterThrowing |
| AppApplicationController | 示例 Controller，index() 方法标注了 @AnnotationAop |
| AppApplication | Spring Boot 启动类 |

## 依赖中间件
- 无

## 快速运行
```bash
mvn spring-boot:run -Pdev
# 访问 http://localhost:8080/ 观察切面日志输出
# 运行单元测试
mvn test -Pdev
```

## 关键代码路径
- 切面: src/main/java/.../LogsAspect.java
- 注解: src/main/java/.../AnnotationAop.java
- Controller: src/main/java/.../AppApplicationController.java
