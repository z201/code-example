package cn.z201.example.spring.aop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Spring-Aop-Annotation 模块单元测试
 * 测 LogsAspect.getDeclaredAnnotation 反射逻辑 + Controller 业务逻辑
 */
@DisplayName("Spring-Aop-Annotation 模块测试")
class SpringAopAnnotationUnitTest {

    private LogsAspect logsAspect;

    @BeforeEach
    void setUp() {
        logsAspect = new LogsAspect();
    }

    // ============ AnnotationAop 注解基本校验 ============

    @Test
    @DisplayName("AnnotationAop 保留策略为 RUNTIME，目标为 METHOD")
    void annotation_shouldBeRuntimeRetention() {
        java.lang.annotation.Retention retention = AnnotationAop.class
                .getAnnotation(java.lang.annotation.Retention.class);
        assertNotNull(retention);
        assertEquals(java.lang.annotation.RetentionPolicy.RUNTIME, retention.value());

        java.lang.annotation.Target target = AnnotationAop.class
                .getAnnotation(java.lang.annotation.Target.class);
        assertNotNull(target);
        assertArrayEquals(new java.lang.annotation.ElementType[]{java.lang.annotation.ElementType.METHOD},
                target.value());
    }

    // ============ Controller 直接业务逻辑测试 ============

    @Test
    @DisplayName("AppApplicationController.index 返回 code=200")
    void controller_index_shouldReturnCode200() {
        AppApplicationController controller = new AppApplicationController();
        Object result = controller.index();
        assertTrue(result instanceof Map);
        Map<?, ?> map = (Map<?, ?>) result;
        assertEquals("200", map.get("code"));
    }

    // ============ LogsAspect.getDeclaredAnnotation 反射逻辑 ============

    @Test
    @DisplayName("getDeclaredAnnotation 能正确取出方法上的 @AnnotationAop")
    void getDeclaredAnnotation_shouldReturnAnnotation() throws Throwable {
        // mock JoinPoint，让其指向 AppApplicationController#index
        JoinPoint joinPoint = mock(JoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);

        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getTarget()).thenReturn(new AppApplicationController());
        when(signature.getName()).thenReturn("index");
        when(signature.getParameterTypes()).thenReturn(new Class[0]);

        AnnotationAop annotation = logsAspect.getDeclaredAnnotation(joinPoint);

        assertNotNull(annotation);
        assertEquals("index", annotation.value());
    }

    @Test
    @DisplayName("getDeclaredAnnotation 无注解时返回 null")
    void getDeclaredAnnotation_noAnnotation_returnsNull() throws Throwable {
        // 无 @AnnotationAop 的普通方法
        JoinPoint joinPoint = mock(JoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);

        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getTarget()).thenReturn(new Object());
        when(signature.getName()).thenReturn("toString");
        when(signature.getParameterTypes()).thenReturn(new Class[0]);

        AnnotationAop annotation = logsAspect.getDeclaredAnnotation(joinPoint);

        assertNull(annotation);
    }

    @Test
    @DisplayName("before 通知：getArgs 返回空数组/非空数组都能正常走通")
    void before_emptyArgs_shouldPass() {
        JoinPoint joinPoint = mock(JoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getTarget()).thenReturn(new AppApplicationController());
        when(joinPoint.getArgs()).thenReturn(new Object[]{});
        when(signature.getName()).thenReturn("index");
        when(signature.getParameterTypes()).thenReturn(new Class[0]);

        assertDoesNotThrow(() -> logsAspect.before(joinPoint));
    }

    @Test
    @DisplayName("before 通知：有参数时正常走通")
    void before_withArgs_shouldPass() {
        JoinPoint joinPoint = mock(JoinPoint.class);
        MethodSignature signature = mock(MethodSignature.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getTarget()).thenReturn(new AppApplicationController());
        when(joinPoint.getArgs()).thenReturn(new Object[]{"arg1", 42});
        when(signature.getName()).thenReturn("index");
        when(signature.getParameterTypes()).thenReturn(new Class[0]);

        assertDoesNotThrow(() -> logsAspect.before(joinPoint));
    }

}
