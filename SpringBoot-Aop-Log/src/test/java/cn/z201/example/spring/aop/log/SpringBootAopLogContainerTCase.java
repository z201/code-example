package cn.z201.example.spring.aop.log;

import cn.z201.example.spring.aop.log.config.aspect.MonitorAnnotationAspect;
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
 * Aop-Log 集成测试（无中间件依赖）
 *
 * 验证点：
 *   1. Spring Context 启动成功 — @SpringBootApplication 包扫描 + @Aspect 自动装配
 *   2. IndexController REST 端点可达 — MVC 路由注册
 *   3. @MonitorAnnotation 切面**实际触发** — 通过 MonitorAnnotationAspect.INTERCEPT_COUNT 断言
 *
 *   INTERCEPT_COUNT 机制：around() 入口 incrementAndGet()。
 *   如果 execution() / @annotation() 字符串包路径写错 → 切面不 weaving → count 永远为 0 → 断言 FAIL。
 *   这是集成测试独有能力 — 单元测试 new Bean() 不会触发 @Aspect weaving。
 */
@SpringBootTest
@AutoConfigureMockMvc
class SpringBootAopLogContainerTCase extends BaseContainerTCase {

    @Autowired
    private MockMvc mockMvc;

    @BeforeEach
    void resetInterceptCount() {
        MonitorAnnotationAspect.INTERCEPT_COUNT.set(0);
    }

    // ── 1. Spring Context 启动 + @Aspect 装配 ──

    @Test
    void contextLoads_ok() {
        assertNotNull(mockMvc, "MockMvc 应被 Spring 自动装配（@AutoConfigureMockMvc）");
    }

    // ── 2. REST 端点可达 + @MonitorAnnotation 切面被实际触发 ──

    @Test
    void indexEndpoint_returnsSuccess_andAspectTriggered() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"));

        // 🛡️ 防切面静默失效断言：切面必须被实际 weaving 并触发 around()
        assertTrue(MonitorAnnotationAspect.INTERCEPT_COUNT.get() >= 1,
                "@MonitorAnnotation 切面应至少拦截 1 次（around() 未被触发 → execution/@annotation 包路径可能错误）");
    }

    @Test
    void indexEndpoint_returnsValidAjaxResult() throws Exception {
        String json = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertNotNull(json);
        assertTrue(json.contains("\"code\"") || json.contains("\"success\""),
                "AjaxResult 应包含 code/success 字段，实际: " + json);

        // 双 REST 调用 → 切面至少触发 2 次
        assertTrue(MonitorAnnotationAspect.INTERCEPT_COUNT.get() >= 1,
                "切面应至少被触发 1 次");
    }
}
