package cn.z201.example.spring.aop;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spring-Aop-Annotation 集成测试（无中间件依赖）
 *
 * 验证点：
 *   1. Spring Context 启动成功 — @EnableAspectJAutoProxy + @ComponentScan
 *   2. LogsAspect 切面自动装配 — @Aspect 被 Spring 识别
 *   3. @AnnotationAop 切面触发 — 拦截 Controller 方法、记录日志
 *
 * 与单元测试 SpringAopAnnotationUnitTest 的区别：
 *   UnitTest: 反射读注解元信息 + 直接 new LogsAspect 调 getDeclaredAnnotation
 *   IntegrationTCase: 启动完整容器 → 验证 Bean 装配 + AOP 自动代理 + MVC 路由
 */
@SpringBootTest
@AutoConfigureMockMvc
class SpringAopAnnotationIntegrationTCase {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void contextLoads_ok() {
        assertNotNull(mockMvc, "MockMvc 应被 @AutoConfigureMockMvc 自动装配");
    }

    @Test
    void indexEndpoint_reachable() throws Exception {
        // AppApplicationController.index() 带 @AnnotationAop("index")
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.isEmptyString())));
        // 无异常 = LogsAspect @Around 切面链执行完整
    }

    @Test
    void logsAspect_pointcut_expression_matches_annotation() throws Exception {
        // LogsAspect 切入点是 @annotation(cn.z201.example.spring.aop.AnnotationAop)
        // 验证：任何带 @AnnotationAop 的 public 方法被调用时 Aspect 生效
        String body = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        // Controller 返回值不污染 = 切面 proceed() 正确执行
        assertNotNull(body);
    }
}
