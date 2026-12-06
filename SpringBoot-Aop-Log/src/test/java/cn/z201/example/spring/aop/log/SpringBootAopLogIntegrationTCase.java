package cn.z201.example.spring.aop.log;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Aop-Log 集成测试（无中间件依赖）
 *
 * 验证点：
 *   1. Spring Context 启动成功 — @SpringBootApplication 包扫描 + @Aspect 自动装配
 *   2. IndexController REST 端点可达 — MVC 路由注册
 *   3. @MonitorAnnotation 切面触发 — 拦截 Controller 方法、记录耗时（IntegrationTCase 不验证日志内容，验证切面链不抛异常）
 *
 * 与单元测试 AopLogUnitTest 的区别：
 *   UnitTest: 不启动 Spring，直接 new Bean 测核心逻辑
 *   IntegrationTCase: 启动完整容器，验证 Bean 装配 + AOP + MVC 三层协同
 *
 * 运行：mvn -pl SpringBoot-Aop-Log failsafe:integration-test -Dspring.profiles.active=test
 * （failsafe 默认集成测试模式，不要求 MySQL/Redis/ZK 中间件）
 */
@SpringBootTest
@AutoConfigureMockMvc
class SpringBootAopLogIntegrationTCase {

    @Autowired
    private MockMvc mockMvc;

    // ── 1. Spring Context 启动 + @Aspect 装配 ──

    @Test
    void contextLoads_ok() {
        // 上下文加载成功 = @SpringBootApplication + @Aspect + @Component 扫描全部正常
        assertNotNull(mockMvc, "MockMvc 应被 Spring 自动装配（@AutoConfigureMockMvc）");
    }

    // ── 2. REST 端点可达 + @MonitorAnnotation 切面不抛异常 ──

    @Test
    void indexEndpoint_returnsSuccess() throws Exception {
        // IndexController.index() 带 @MonitorAnnotation — 切面会拦截并记录
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"));
        // 无异常 = 切面链（Around → 前置 → 目标 → 后置 → 返回）执行完整
    }

    @Test
    void indexEndpoint_returnsValidAjaxResult() throws Exception {
        // AjaxResult.success() 应返回 JSON，切面不污染返回值
        String json = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertNotNull(json);
        assertTrue(json.contains("\"code\"") || json.contains("\"success\""),
                "AjaxResult 应包含 code/success 字段，实际: " + json);
    }
}
