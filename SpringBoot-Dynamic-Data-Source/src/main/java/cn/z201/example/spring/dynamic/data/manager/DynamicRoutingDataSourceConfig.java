
package cn.z201.example.spring.dynamic.data.manager;

import cn.z201.example.spring.dynamic.data.dao.TenantInfoDao;
import cn.z201.example.spring.dynamic.data.entity.TenantInfo;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.logging.slf4j.Slf4jImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author z201.coding@gmail.com
 **/
@Configuration
public class DynamicRoutingDataSourceConfig {

    private static final Logger logger = LoggerFactory.getLogger(DynamicRoutingDataSourceConfig.class);

    @Autowired
    ApplicationContext applicationContext;

    @Autowired
    Environment env;

    @Lazy
    @Resource
    TenantInfoDao tenantInfoDao;

    /**
     * 手动创建 master DataSource，从 Environment 读取 spring.datasource.* 配置。
     * 不依赖 DataSourceProperties 自动绑定——后者在手动 DataSource bean 存在时可能不生效。
     */
    @Bean(DynamicDataSourceConstant.MASTER)
    @Primary
    public DataSource master() {
        String url = env.getProperty("spring.datasource.url");
        String hikariJdbcUrl = env.getProperty("spring.datasource.hikari.jdbc-url");
        String finalUrl = url != null ? url : hikariJdbcUrl;
        String username = env.getProperty("spring.datasource.username", "root");
        String password = env.getProperty("spring.datasource.password", "root");
        String driver = env.getProperty("spring.datasource.driver-class-name",
                env.getProperty("spring.datasource.hikari.driver-class-name",
                        "com.mysql.cj.jdbc.Driver"));

        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(finalUrl);
        config.setUsername(username);
        config.setPassword(password);
        config.setDriverClassName(driver);
        config.setMaximumPoolSize(env.getProperty("spring.datasource.hikari.maximum-pool-size", Integer.class, 20));
        config.setMinimumIdle(env.getProperty("spring.datasource.hikari.minimum-idle", Integer.class, 5));
        config.setIdleTimeout(env.getProperty("spring.datasource.hikari.idle-timeout", Long.class, 600000L));
        config.setConnectionTimeout(env.getProperty("spring.datasource.hikari.connection-timeout", Long.class, 30000L));
        config.setMaxLifetime(env.getProperty("spring.datasource.hikari.max-lifetime", Long.class, 1800000L));

        logger.info("🔧 创建 master DataSource: url={}, username={}", finalUrl, username);
        return new HikariDataSource(config);
    }

    @Bean
    public DynamicRoutingDataSource dynamicRoutingDataSource() {
        DataSource dataSource = applicationContext.getBean(DynamicDataSourceConstant.MASTER, DataSource.class);
        logger.info("✅ master DataSource bean 拿到了: {}", dataSource.getClass().getSimpleName());
        try {
            List<String> dataBasesList = new JdbcTemplate(dataSource).queryForList("SELECT DATABASE()", String.class);
            logger.info("✅ 数据库连接成功: {}", dataBasesList);
            if (CollectionUtils.isEmpty(dataBasesList)) {
                ClassPathResource classPathResource = new ClassPathResource("create.sql");
                try {
                    ScriptUtils.executeSqlScript(dataSource.getConnection(), classPathResource);
                }
                catch (SQLException e) {
                    logger.warn("create.sql 执行失败: {}", e.getMessage());
                }
            }
        } catch (Exception e) {
            logger.warn("master DataSource 连接测试跳过: {}", e.getMessage());
        }

        DynamicRoutingDataSource drds = new DynamicRoutingDataSource();
        drds.setDynamicRoutingDataSource(dataSource, new HashMap<>());
        return drds;
    }

    /**
     * 在 ApplicationContext 完全启动后再初始化动态租户数据源。
     * 不能用 @PostConstruct —— Configuration 类的 @PostConstruct 在类本身还没创建完时就执行，
     * 此时 applicationContext.getBean() 会触发循环依赖。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void initDynamicDataSource() {
        logger.info("initDynamicDataSource ...");
        DynamicRoutingDataSource dynamicRoutingDataSource = applicationContext.getBean(DynamicRoutingDataSource.class);
        HikariDataSource master = (HikariDataSource) applicationContext.getBean(DynamicDataSourceConstant.MASTER);
        Map<Object, Object> dataSourceMap = new HashMap<>();
        try {
            List<TenantInfo> tenantInfoList = tenantInfoDao.selectList(null);
            tenantInfoList.forEach(i -> {
                logger.info(" init  dataSource {}", i.getTenantName());
                HikariConfig hikariConfig = new HikariConfig();
                hikariConfig.setDriverClassName(i.getDatasourceDriver());
                hikariConfig.setJdbcUrl(i.getDatasourceUrl());
                hikariConfig.setUsername(i.getDatasourceUsername());
                hikariConfig.setPassword(i.getDatasourcePassword());
                hikariConfig.setMaximumPoolSize(20);
                hikariConfig.setMinimumIdle(2);
                hikariConfig.setIdleTimeout(600000);
                hikariConfig.setConnectionTimeout(30000);
                hikariConfig.setMaxLifetime(1800000);
                dataSourceMap.put(i.getTenantId(), new HikariDataSource(hikariConfig));
            });
            dynamicRoutingDataSource.setDynamicRoutingDataSource(master, dataSourceMap);
            logger.info("initDynamicDataSource 完成，动态数据源数量: {}", dataSourceMap.size());
        } catch (Exception e) {
            logger.warn("initDynamicDataSource 跳过（可能无 tenant_info 数据）: {}", e.getMessage());
        }
    }

    @Bean
    public MybatisSqlSessionFactoryBean sqlSessionFactoryBean(
            @Qualifier("dynamicRoutingDataSource") DynamicRoutingDataSource dynamicRoutingDataSource) throws Exception {
        MybatisSqlSessionFactoryBean sessionFactory = new MybatisSqlSessionFactoryBean();
        sessionFactory.setDataSource(dynamicRoutingDataSource);
        sessionFactory
                .setMapperLocations(new PathMatchingResourcePatternResolver().getResources("classpath:mapper/*.xml"));
        sessionFactory.setTypeAliasesPackage("cn.z201.dynamic.persistence.entity");
        MybatisConfiguration config = new MybatisConfiguration();
        config.setMapUnderscoreToCamelCase(true);
        config.setLogImpl(Slf4jImpl.class);
        sessionFactory.setConfiguration(config);
        return sessionFactory;
    }

    @Bean
    public PlatformTransactionManager transactionManager(
            @Qualifier("dynamicRoutingDataSource") DynamicRoutingDataSource dynamicRoutingDataSource) {
        return new DataSourceTransactionManager(dynamicRoutingDataSource);
    }

    @Bean
    public DynamicJdbcTemplateManager dynamicJdbcTemplateManager(
            @Qualifier("dynamicRoutingDataSource") DynamicRoutingDataSource dynamicRoutingDataSource) {
        return new DynamicJdbcTemplateManager(dynamicRoutingDataSource);
    }

}
