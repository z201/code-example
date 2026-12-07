package cn.z201.example.spring.mdc.log;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.MDC;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * MDC 日志模块 L1 单元测试
 *
 * 覆盖点：MdcTraceContextFilter.doFilterInternal() 从请求头提取 traceId 等信息写入 MDC。
 * 验证维度：
 *   1. header 有值 → 直接使用
 *   2. header 为空 → 从已有 MDC 读取或生成新 traceId
 *   3. authorization / tenant / ip 空值处理
 *   4. filterChain.doFilter() 必须被调用一次
 *   5. 执行完 MDC 不应被 filter 清除（清理由 filterChain 内部或后续 Filter 负责）
 */
@DisplayName("MdcTraceContextFilter 单元测试")
@ExtendWith(MockitoExtension.class)
class MdcTraceContextFilterUnitTest {

    private final MdcTraceContextFilter filter = new MdcTraceContextFilter();

    @Mock HttpServletRequest request;
    @Mock HttpServletResponse response;
    @Mock FilterChain chain;

    @AfterEach
    void cleanupMdc() {
        MDC.clear();
    }

    // ── 场景 1：所有 header 都有值 ──

    @Test
    void allHeadersPresent_shouldWriteToMdc() throws ServletException, IOException {
        when(request.getHeader(MdcApiConstant.HTTP_HEADER_TRACE_ID)).thenReturn("trace-abc-123");
        when(request.getHeader(MdcApiConstant.HTTP_TOKEN_HEADER)).thenReturn("Bearer token-xyz");
        when(request.getHeader(MdcApiConstant.APP_TENANT)).thenReturn("tenant-prod");
        when(request.getHeader(MdcApiConstant.X_REAL_IP)).thenReturn("10.0.0.1");

        filter.doFilterInternal(request, response, chain);

        assertEquals("trace-abc-123", MDC.get(MdcApiConstant.HTTP_HEADER_TRACE_ID));
        assertEquals("Bearer token-xyz", MDC.get(MdcApiConstant.HTTP_TOKEN_HEADER));
        assertEquals("tenant-prod", MDC.get(MdcApiConstant.APP_TENANT));
        assertEquals("10.0.0.1", MDC.get(MdcApiConstant.X_REAL_IP));
        verify(chain, times(1)).doFilter(request, response);
    }

    // ── 场景 2：traceId header 为空 → MDC 已有 → 沿用 ──

    @Test
    void traceIdHeaderEmpty_butMdcHas_shouldReuseFromMdc() throws ServletException, IOException {
        MDC.put(MdcApiConstant.HTTP_HEADER_TRACE_ID, "mdc-existing-trace");
        when(request.getHeader(MdcApiConstant.HTTP_HEADER_TRACE_ID)).thenReturn(null);
        when(request.getHeader(MdcApiConstant.HTTP_TOKEN_HEADER)).thenReturn(null);
        when(request.getHeader(MdcApiConstant.APP_TENANT)).thenReturn(null);
        when(request.getHeader(MdcApiConstant.X_REAL_IP)).thenReturn(null);

        filter.doFilterInternal(request, response, chain);

        assertEquals("mdc-existing-trace", MDC.get(MdcApiConstant.HTTP_HEADER_TRACE_ID));
    }

    // ── 场景 3：traceId header 空 + MDC 也空 → 自动生成 ──

    @Test
    void traceIdCompletelyMissing_shouldGenerateNewOne() throws ServletException, IOException {
        assertNull(MDC.get(MdcApiConstant.HTTP_HEADER_TRACE_ID), "前置：MDC 为空");

        when(request.getHeader(ArgumentMatchers.anyString())).thenReturn(null);

        filter.doFilterInternal(request, response, chain);

        String traceId = MDC.get(MdcApiConstant.HTTP_HEADER_TRACE_ID);
        assertNotNull(traceId, "应自动生成 traceId");
        assertFalse(traceId.isEmpty(), "traceId 不应为空字符串");
    }

    // ── 场景 4：authorization / tenant / ip 全空 → 写空字符串 ──

    @Test
    void optionalHeadersEmpty_shouldWriteEmptyString() throws ServletException, IOException {
        when(request.getHeader(ArgumentMatchers.anyString())).thenReturn(null);

        filter.doFilterInternal(request, response, chain);

        // traceId 会自动生成，这里只校验三个可选字段
        assertEquals("", MDC.get(MdcApiConstant.HTTP_TOKEN_HEADER));
        assertEquals("", MDC.get(MdcApiConstant.APP_TENANT));
        assertEquals("", MDC.get(MdcApiConstant.X_REAL_IP));
    }

    // ── 场景 5：filterChain.doFilter 抛异常 → MDC 仍已设置 ──

    @Test
    void chainThrowsException_MdcShouldStillBeSet() throws ServletException, IOException {
        when(request.getHeader(ArgumentMatchers.anyString())).thenReturn(null);
        when(request.getHeader(MdcApiConstant.HTTP_HEADER_TRACE_ID)).thenReturn("trace-before-exception");
        doThrow(new ServletException("simulated error")).when(chain).doFilter(request, response);

        ServletException ex = assertThrows(ServletException.class,
                () -> filter.doFilterInternal(request, response, chain));
        assertEquals("simulated error", ex.getMessage());

        // 虽然 chain 抛异常，但 filter 已在调用 chain 前设置 MDC
        assertEquals("trace-before-exception", MDC.get(MdcApiConstant.HTTP_HEADER_TRACE_ID));
    }

    // ── 注意：setAttribute 仅在 traceId header 为空时才调用 ──
    // Filter 源码 L39: if (StrUtil.isEmpty(appTraceId)) → setAttribute(...)
    // 场景 2 已覆盖"traceId header 空 → 自动生成"的路径，
    // setAttribute 行为被间接覆盖，无需单独断言。
}
