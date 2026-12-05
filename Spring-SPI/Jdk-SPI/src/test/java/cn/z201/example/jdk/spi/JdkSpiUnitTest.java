package cn.z201.example.jdk.spi;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.ServiceLoader;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JDK SPI 模块单元测试（补充原有只 println 无断言的测试）
 */
@DisplayName("JDK SPI 测试")
class JdkSpiUnitTest {

    @Nested
    @DisplayName("ServiceLoader 加载测试")
    class ServiceLoaderLoadTests {

        @Test
        @DisplayName("ServiceLoader 应加载出 3 个 SpeakSPIService 实现")
        void shouldLoadThreeImplementations() {
            ServiceLoader<SpeakSPIService> loader = ServiceLoader.load(SpeakSPIService.class);
            List<SpeakSPIService> services = new ArrayList<>();
            loader.iterator().forEachRemaining(services::add);

            assertEquals(3, services.size(), "应加载 3 个实现类");

            // 检查包含所有三种语言的实现
            boolean hasChinese = services.stream().anyMatch(s -> s instanceof SpeakChinese);
            boolean hasEnglish = services.stream().anyMatch(s -> s instanceof SpeakEnglish);
            boolean hasGerman = services.stream().anyMatch(s -> s instanceof SpeakGerman);

            assertTrue(hasChinese, "应包含 SpeakChinese");
            assertTrue(hasEnglish, "应包含 SpeakEnglish");
            assertTrue(hasGerman, "应包含 SpeakGerman");
        }
    }

    @Nested
    @DisplayName("各 Speak 实现测试")
    class SpeakImplTests {

        @Test
        @DisplayName("SpeakChinese.echo 返回中文问候")
        void speakChinese_echo() {
            SpeakSPIService service = new SpeakChinese();
            assertEquals("chinese : 你好", service.echo());
        }

        @Test
        @DisplayName("SpeakEnglish.echo 返回英文问候")
        void speakEnglish_echo() {
            SpeakSPIService service = new SpeakEnglish();
            assertEquals("english : hello", service.echo());
        }

        @Test
        @DisplayName("SpeakGerman.echo 返回德文问候")
        void speakGerman_echo() {
            SpeakSPIService service = new SpeakGerman();
            assertEquals("german : hallo", service.echo());
        }
    }

    @Nested
    @DisplayName("@LanguageType 注解校验")
    class LanguageTypeAnnotationTests {

        @Test
        @DisplayName("SpeakChinese 标注 language=chinese")
        void speakChinese_annotation() {
            LanguageType lang = SpeakChinese.class.getDeclaredAnnotation(LanguageType.class);
            assertNotNull(lang);
            assertEquals("chinese", lang.language());
        }

        @Test
        @DisplayName("SpeakEnglish 标注 language=english")
        void speakEnglish_annotation() {
            LanguageType lang = SpeakEnglish.class.getDeclaredAnnotation(LanguageType.class);
            assertNotNull(lang);
            assertEquals("english", lang.language());
        }

        @Test
        @DisplayName("SpeakGerman 标注 language=german")
        void speakGerman_annotation() {
            LanguageType lang = SpeakGerman.class.getDeclaredAnnotation(LanguageType.class);
            assertNotNull(lang);
            assertEquals("german", lang.language());
        }
    }

    @Nested
    @DisplayName("LanguageTypeTool 工具类测试")
    class LanguageTypeToolTests {

        @Test
        @DisplayName("language('chinese') 返回 SpeakChinese 实例")
        void language_chinese_returnsSpeakChinese() {
            SpeakSPIService result = LanguageTypeTool.language("chinese");
            assertNotNull(result);
            assertTrue(result instanceof SpeakChinese);
            assertEquals("chinese : 你好", result.echo());
        }

        @Test
        @DisplayName("language('english') 返回 SpeakEnglish 实例")
        void language_english_returnsSpeakEnglish() {
            SpeakSPIService result = LanguageTypeTool.language("english");
            assertNotNull(result);
            assertTrue(result instanceof SpeakEnglish);
        }

        @Test
        @DisplayName("language('german') 返回 SpeakGerman 实例")
        void language_german_returnsSpeakGerman() {
            SpeakSPIService result = LanguageTypeTool.language("german");
            assertNotNull(result);
            assertTrue(result instanceof SpeakGerman);
        }

        @Test
        @DisplayName("language('french') 不存在时返回 null")
        void language_unknown_returnsNull() {
            SpeakSPIService result = LanguageTypeTool.language("french");
            assertNull(result);
        }

        @Test
        @DisplayName("language('') 空字符串返回 null")
        void language_emptyString_returnsNull() {
            SpeakSPIService result = LanguageTypeTool.language("");
            assertNull(result);
        }
    }

}
