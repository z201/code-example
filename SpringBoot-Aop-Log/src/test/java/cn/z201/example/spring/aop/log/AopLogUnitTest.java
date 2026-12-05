package cn.z201.example.spring.aop.log;

import cn.z201.example.spring.aop.log.config.core.AjaxResult;
import cn.z201.example.spring.aop.log.config.core.SysConstant;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AOP-Log 模块纯单元测试（不启动 Spring Context）
 *
 * @author z201
 */
@DisplayName("Aop-Log 核心类测试")
class AopLogUnitTest {

    // ──── AjaxResult 测试 ────

    @Test
    @DisplayName("AjaxResult.success() 无参构建成功")
    void ajaxResult_success_noArgs() {
        AjaxResult<Object> result = AjaxResult.success();
        assertTrue(result.getSuccess());
        assertEquals(SysConstant.ResultCode.SUCCESS, result.getCode());
        assertNull(result.getMessage());
        assertNull(result.getData());
    }

    @Test
    @DisplayName("AjaxResult.success(msg) 带消息构建")
    void ajaxResult_success_withMsg() {
        AjaxResult<Object> result = AjaxResult.success("ok");
        assertTrue(result.getSuccess());
        assertEquals("ok", result.getMessage());
    }

    @Test
    @DisplayName("AjaxResult.success(data) 带数据构建")
    void ajaxResult_success_withData() {
        String data = "hello";
        AjaxResult<String> result = AjaxResult.success(data);
        assertTrue(result.getSuccess());
        assertEquals("hello", result.getData());
    }

    @Test
    @DisplayName("AjaxResult.failure() 失败构建")
    void ajaxResult_failure() {
        AjaxResult<Object> result = AjaxResult.failure("error");
        assertFalse(result.getSuccess());
        assertEquals(SysConstant.ResultCode.FAILURE, result.getCode());
        assertEquals("error", result.getMessage());
    }

    @Test
    @DisplayName("AjaxResult.failure(code, msg) 自定义错误码")
    void ajaxResult_failure_withCode() {
        AjaxResult<Object> result = AjaxResult.failure(400, "bad request");
        assertFalse(result.getSuccess());
        assertEquals(400, result.getCode());
    }

    // ──── SysConstant 测试 ────

    @Test
    @DisplayName("SysConstant.ResultCode 常量正确")
    void sysConstant_resultCode() {
        assertEquals(200, SysConstant.ResultCode.SUCCESS);
        assertEquals(500, SysConstant.ResultCode.FAILURE);
        assertEquals("z201", SysConstant.SA);
        assertEquals("application/json; charset=utf-8", SysConstant.CONTENT_TYPE);
    }

    // ──── Gson 配置测试（JsonConfiguration 里的 Gson 行为）────

    @Test
    @DisplayName("Gson disableHtmlEscaping 不转义 < > 等")
    void gson_disableHtmlEscaping() {
        Gson gson = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
        String json = gson.toJson("<script>alert('xss')</script>");
        // disableHtmlEscaping 不转义尖括号
        assertTrue(json.contains("<script>"), "应保持原始尖括号");
    }

    @Test
    @DisplayName("Gson serializeNulls 序列化 null 字段")
    void gson_serializeNulls() {
        Gson gson = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("name", "test");
        map.put("desc", null);
        String json = gson.toJson(map);
        assertTrue(json.contains("\"desc\":null"), "serializeNulls 应输出 null 字段");
    }

    @Test
    @DisplayName("Gson 默认行为会跳过 null 字段")
    void gson_defaultSkipsNulls() {
        Gson gson = new Gson();
        java.util.Map<String, Object> map = new java.util.HashMap<>();
        map.put("name", "test");
        map.put("desc", null);
        String json = gson.toJson(map);
        assertFalse(json.contains("null"), "默认 Gson 应跳过 null 字段");
    }

    // ──── AjaxResult 序列化测试（用项目同款 Gson）────

    @Test
    @DisplayName("AjaxResult.success(data) 用项目 Gson 序列化")
    void ajaxResult_gsonSerialization() {
        Gson gson = new GsonBuilder().disableHtmlEscaping().serializeNulls().create();
        AjaxResult<String> result = AjaxResult.success("hello-world");
        String json = gson.toJson(result);
        assertTrue(json.contains("\"success\":true"));
        assertTrue(json.contains("\"code\":200"));
        assertTrue(json.contains("\"data\":\"hello-world\""));
    }
}
