# SpringBoot-Email

## 说明
基于 Spring Boot Starter Mail 实现的邮件发送服务，支持三种场景：简单文本邮件、带附件邮件、Thymeleaf 模板渲染的 HTML 邮件。通过 MailProperties 自动配置邮件服务器参数，JavaMailSender 发送消息。

## 核心类
| 类名 | 职责 |
|------|------|
| MailServiceI | 邮件服务接口 |
| MailServiceImpl | 实现类，sendSimpleMail/sendAttachmentMail/sendTemplateMail |
| ThymeleafTemplateConfig | Thymeleaf 模板引擎配置 |
| AppApplication | 启动类 |

## 依赖中间件
- 邮件服务器（需要配置 spring-boot-starter-mail 参数）

## 快速运行
```bash
# 在 application-dev.yml 中配置 SMTP 账号密码
# 运行测试（先确保配置正确）
mvn test -Dtest=AppApplicationTest -Pdev
```

## 关键代码路径
- Service: src/main/java/.../MailServiceImpl.java
- 模板: src/main/resources/templates/emailTemplate.html
- 配置: src/main/resources/application-dev.yml
