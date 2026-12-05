package cn.z201.example.spring.spi;

import cn.z201.example.jdk.spi.LanguageType;
import cn.z201.example.jdk.spi.SpeakSPIService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.serviceloader.ServiceLoaderFactoryBean;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-SPI 模块补充单元测试（原有 setUp 只有 println）
 */
@DisplayName("SpringBoot SPI 测试")
class SpringBootSpiUnitTest {

    @Test
    @DisplayName("ServiceLoaderFactoryBean 正确配置 serviceType")
    void serviceLoaderFactoryBean_configuration() {
        ServiceLoaderFactoryBean factory = new ServiceLoaderFactoryBean();
        factory.setServiceType(SpeakSPIService.class);
        // ServiceLoaderFactoryBean.getObjectType() 返回的是 ServiceLoader.class（工厂返回对象类型）
        assertEquals(ServiceLoader.class, factory.getObjectType());
    }

    @Test
    @DisplayName("Spring Context 加载后能从 ServiceLoader 获取 SPI 实现")
    void springContext_canGetSpiServices() {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        ctx.register(SpeakSPIServiceConfig.class);
        ctx.refresh();

        ServiceLoader<SpeakSPIService> loader = ctx.getBean("initBeanFactoryServiceLoaderFactoryBean",
                ServiceLoader.class);

        List<SpeakSPIService> services = new ArrayList<>();
        loader.iterator().forEachRemaining(services::add);

        assertEquals(3, services.size());
        ctx.close();
    }

    @Test
    @DisplayName("基于 @LanguageType 注解注册 Bean 后可按 Bean name 查找")
    void registerByAnnotation_canLookupByName() {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        ctx.register(SpeakSPIServiceConfig.class);
        ctx.refresh();

        // 从 ServiceLoader 取出实现，用注解的 language 值注册为 Bean
        ServiceLoader<SpeakSPIService> loader = ctx.getBean("initBeanFactoryServiceLoaderFactoryBean",
                ServiceLoader.class);
        Iterator<SpeakSPIService> it = loader.iterator();
        while (it.hasNext()) {
            SpeakSPIService svc = it.next();
            Class<?> clazz = svc.getClass();
            LanguageType annotation = clazz.getDeclaredAnnotation(LanguageType.class);
            if (annotation != null) {
                ctx.registerBean(annotation.language(), clazz);
            }
        }

        // 验证按注解名注册的 Bean
        Map<String, SpeakSPIService> beans = ctx.getBeansOfType(SpeakSPIService.class);
        assertTrue(beans.containsKey("chinese"));
        assertTrue(beans.containsKey("english"));
        assertTrue(beans.containsKey("german"));
        assertEquals("chinese : 你好", beans.get("chinese").echo());
        assertEquals("english : hello", beans.get("english").echo());
        assertEquals("german : hallo", beans.get("german").echo());

        ctx.close();
    }

    @Test
    @DisplayName("SpeakSPIServiceConfig 的 ServiceLoaderFactoryBean Bean 名称为 'initBeanFactoryServiceLoaderFactoryBean'")
    void configBean_nameMatches() {
        AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
        ctx.register(SpeakSPIServiceConfig.class);
        ctx.refresh();

        assertTrue(ctx.containsBean("initBeanFactoryServiceLoaderFactoryBean"));
        ctx.close();
    }

}
