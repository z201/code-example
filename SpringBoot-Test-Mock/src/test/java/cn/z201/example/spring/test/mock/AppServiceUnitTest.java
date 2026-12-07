package cn.z201.example.spring.test.mock;

import cn.z201.example.spring.test.mock.AppServiceI;
import cn.z201.example.spring.test.mock.AppVo;
import cn.z201.example.spring.test.mock.JsonTool;
import lombok.extern.slf4j.Slf4j;
import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * 纯 L1 UnitTest — 完全不需要 Spring Boot 上下文。
 * 只 mock AppServiceI 接口，验证 Mockito stub 行为。
 *
 * ❌ 旧代码用了 @SpringBootTest(classes = AppApplication.class) + @ActiveProfiles("dev")
 *    导致 Spring Boot 启动 → data-jdbc 依赖 → 找 MySQL → 本地无 MySQL 崩。
 * ✅ 修复：改用 @Mock (Mockito 原生) + @ExtendWith(MockitoExtension.class)
 *    秒级运行，无中间件依赖。
 */
@Slf4j
@ExtendWith(MockitoExtension.class)  // JUnit 5 + Mockito 原生集成
public class AppServiceUnitTest {

    /** 用 Mockito 原生 @Mock — 不需要 Spring 容器 */
    @Mock
    private AppServiceI appService;

    @Test
    public void testVersion() {
        String key = "mysql";
        Mockito.when(appService.version("")).thenReturn(new AppVo("", "undefined"));
        Mockito.when(appService.version("mysql")).thenReturn(new AppVo("mysql", "5.7.36"));
        Mockito.when(appService.version("redis")).thenReturn(new AppVo("redis", "6.2.6"));
        AppVo appVo = appService.version(key);
        Assertions.assertThat(appVo).isNotNull();
        log.info("{}", JsonTool.toString(appVo));
        Assertions.assertThat(appVo.getVersion()).isEqualTo("5.7.36");
        appVo = appService.version("redis");
        Assertions.assertThat(appVo).isNotNull();
        log.info("{}", JsonTool.toString(appVo));
        Assertions.assertThat(appVo.getVersion()).isEqualTo("6.2.6");
        appVo = appService.version("");
        Assertions.assertThat(appVo).isNotNull();
        log.info("{}", JsonTool.toString(appVo));
        Assertions.assertThat(appVo.getVersion()).isEqualTo("undefined");
    }
}
