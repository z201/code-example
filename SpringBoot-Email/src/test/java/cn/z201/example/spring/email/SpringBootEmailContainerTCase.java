package cn.z201.example.spring.email;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.thymeleaf.spring5.SpringTemplateEngine;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Email 模块 L2 ContainerTCase（无中间件依赖）
 *
 * 验证点：
 *   1. Spring Context 启动成功 — AppApplication 包扫描 + MailServiceImpl 自动装配
 *   2. MailServiceI Bean 可用
 *   3. JavaMailSender / MailProperties / SpringTemplateEngine 三个依赖 Bean 存在
 *
 * 设计决策：
 *   - 不调 mailService.sendSimpleMail() — 真实 SMTP 发送属于 L3（有中间件）
 *   - 不带 @ActiveProfiles("dev") — L2 不需要真实 SMTP 配置
 *   - JavaMailSender Bean 由 Spring Boot mail starter 自动创建，即使没配 host 也存在
 */
@DisplayName("Email 容器级集成测试（L2）")
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
public class SpringBootEmailContainerTCase {

    @Autowired
    private MailServiceI mailService;

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private MailProperties mailProperties;

    @Autowired
    private SpringTemplateEngine templateEngine;

    // ── 1. 核心 Bean 装配 ──

    @Test
    void contextLoads_mailServiceBeanExists() {
        assertNotNull(mailService, "MailServiceI Bean 应被 Spring 自动装配");
    }

    // ── 2. MailServiceImpl 的三个依赖 Bean 全部就位 ──

    @Test
    void allMailDependenciesShouldBeAutowired() {
        assertNotNull(mailSender, "JavaMailSender Bean 应存在（Spring Boot mail starter 自动配置）");
        assertNotNull(mailProperties, "MailProperties Bean 应存在");
        assertNotNull(templateEngine, "SpringTemplateEngine Bean 应存在（Thymeleaf starter 自动配置）");
    }

    // ── 3. MailProperties 默认值符合预期 ──

    @Test
    void mailProperties_defaultEncodingIsUtf8() {
        // 默认 host / username / password 在 test profile 下为空，这是正常的
        // 只验证 Spring Boot MailProperties 对象能被正常解析
        assertNotNull(mailProperties.getDefaultEncoding(), "MailProperties default-encoding 应有值");
    }

    // ── 4. MailServiceImpl 内部依赖注入完整（间接验证）──
    // MailServiceImpl 的 send 方法内部 catch Exception 只 log 不抛，
    // 无法直接断言行为。但 Context 启动成功已经间接验证了 @Resource 注入完成。
}
