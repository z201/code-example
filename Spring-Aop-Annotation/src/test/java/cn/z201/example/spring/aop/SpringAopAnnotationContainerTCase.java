package cn.z201.example.spring.aop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import cn.z201.example.test.support.BaseContainerTCase;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Spring-Aop-Annotation 集成测试（无中间件依赖）
 *
 * 验证点：
 *   1. Spring Context 启动成功 — @EnableAspectJAutoProxy + @ComponentScan
 *   2. LogsAspect 切面自动装配 — @Aspect 被 Spring 识别
 *   3. @AnnotationAop 切面**实际触发** — 通过 LogsAspect.INTERCEPT_COUNT 断言
 */
@SpringBootTest
@AutoConfigureMockMvc
class SpringAopAnnotationContainerTCase extends BaseContainerTCase {

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void resetInterceptCount() {
        LogsAspect.INTERCEPT_COUNT.set(0);
    }

    @Test
    void contextLoads_ok() {
        assertNotNull(mockMvc, "MockMvc 应被 @AutoConfigureMockMvc 自动装配");
    }

    @Test
    void indexEndpoint_reachable_andAspectTriggered() throws Exception {
        // AppApplicationController.index() 带 @AnnotationAop("index")
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.isEmptyString())));

        // 🛡️ 防切面静默失效断言：LogsAspect @Before 通知必须被触发
        assertTrue(LogsAspect.INTERCEPT_COUNT.get() >= 1,
                "LogsAspect 切面应至少触发 1 次（@Before 未执行 → @annotation 切入点可能不匹配）");
    }

    @Test
    void logsAspect_pointcut_expression_matches_annotation() throws Exception {
        String body = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertNotNull(body);
        assertTrue(LogsAspect.INTERCEPT_COUNT.get() >= 1,
                "LogsAspect @Before 应至少触发 1 次");
    }
}
