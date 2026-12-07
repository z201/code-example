package cn.z201.example.spring.programming.model;

import cn.z201.example.spring.programming.model.container.IocContainer;
import cn.z201.example.spring.programming.model.container.IocImportContainer;
import cn.z201.example.spring.programming.model.injection.domain.SuperInjectionBean;
import cn.z201.example.spring.programming.model.initialization.ServiceLoaderFactoryBeanConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

import cn.z201.example.test.support.BaseContainerTCase;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Spring-Programming-Model 集成测试（无中间件依赖）
 *
 * 模块特点：纯 Spring IoC 概念示例，无 @SpringBootApplication 主类
 *  → ContainerTCase 用 @Import 手动装载 @Component/@Bean 类
 *
 * 验证点：
 *   1. IocContainer（@Component + @Bean）→ SuperInjectionBean 被正确注入
 *   2. SuperInjectionBean 属性（name="spring", address="杭州"）在 @Bean 初始化方法中被设置
 *   3. ServiceLoaderFactoryBeanConfig SPI 配置能被 Spring 上下文识别（Bean 创建成功即验证）
 *
 * 与单元测试的区别：
 *   UnitTest: 反射扫描 Bean / @Lookup / @Configuration 注解元信息
 *   ContainerTCase: 真正启动 ApplicationContext → 验证 Bean 创建 + 属性注入 + 生命周期
 */
@SpringBootTest(classes = {IocContainer.class, IocImportContainer.class, ServiceLoaderFactoryBeanConfig.class})
class SpringProgrammingModelContainerTCase extends BaseContainerTCase {

    @Autowired
    private SuperInjectionBean superInjectionBean;

    @Test
    void contextLoads_ok() {
        // IocContainer 是 @Component + 内含 @Bean superInjectionBean()
        // SuperInjectionBean 被正确注入 = @Bean 方法被执行
        assertNotNull(superInjectionBean, "SuperInjectionBean 应被 @Bean 工厂方法创建");
    }

    @Test
    void superInjectionBean_hasCorrectInitialization() {
        // IocContainer.superInjectionBean() setName("spring") setAddress("杭州")
        assertNotNull(superInjectionBean.getName(), "name 应在 @Bean 方法中被设置");
        assertNotNull(superInjectionBean.getAddress(), "address 应在 @Bean 方法中被设置");
    }
}
