package cn.z201.example.spring.dynamic.data;

import cn.z201.example.spring.dynamic.data.dao.TenantInfoDao;
import cn.z201.example.spring.dynamic.data.entity.TenantInfo;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Dynamic-Data-Source 集成测试
 *
 * 原 test 在 BeforeEach 里动态 CREATE DATABASE（硬编码密码 + ${db} 模板未 eval）— 这是危险设计。
 * 改为测 run-integration.sh mysql-init-all.sql 已建好的 docker_dynamic_data 库上的 tenant_info 表 CRUD。
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDynamicDataSourceIntegrationTCase {

    @BeforeAll
    static void gate() {
        String host = System.getProperty("mysql.host", System.getenv().getOrDefault("MYSQL_HOST", "127.0.0.1"));
        int port = Integer.parseInt(System.getProperty("mysql.port", "3306"));
        log.info("🔒 门禁检测 MySQL 可达性: {}:{}", host, port);
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 3000);
            log.info("✅ MySQL 可达，门禁通过");
        } catch (Exception e) {
            log.warn("⚠️  门禁跳过: MySQL 不可达 - {}", e.getMessage());
            Assumptions.assumeFalse(true, "门禁跳过: MySQL 不可达 - " + e.getMessage());
        }
    }

    @Autowired
    TenantInfoDao tenantInfoDao;

    @Autowired
    JdbcTemplate jdbcTemplate;

    @BeforeEach
    void cleanup() {
        jdbcTemplate.execute("DELETE FROM tenant_info");
    }

    // ── Test 1: TenantInfo insert 单条 + selectById 回读 ──

    @Test
    @Order(1)
    void tenantInsert_thenSelectById_shouldReturnCorrectFields() {
        TenantInfo tenant = new TenantInfo();
        tenant.setTenantId("tenant-" + System.nanoTime());
        tenant.setTenantName("Test Tenant A");
        tenant.setDatasourceUsername("root");
        tenant.setDatasourcePassword("root");
        tenant.setDatasourceDriver("com.mysql.cj.jdbc.Driver");
        tenant.setDatasourceUrl("jdbc:mysql://127.0.0.1:3307/test");
        tenantInfoDao.insert(tenant);

        assertNotNull(tenant.getId(), "MyBatis-Plus 自动填充的 id 不应为 null");

        TenantInfo found = tenantInfoDao.selectById(tenant.getId());
        assertNotNull(found, "selectById 应返回非 null");
        assertEquals(tenant.getTenantId(), found.getTenantId());
        assertEquals("Test Tenant A", found.getTenantName());
        log.info("✅ TenantInfo insert+selectById: tenantId={}", found.getTenantId());
    }

    // ── Test 2: insert 5 条 + selectCount ──

    @Test
    @Order(2)
    void tenantBatchInsert_selectCount_shouldMatch() {
        for (int i = 0; i < 5; i++) {
            TenantInfo t = new TenantInfo();
            t.setTenantId("tenant-batch-" + i);
            t.setTenantName("Batch Tenant " + i);
            t.setDatasourceUsername("root");
            t.setDatasourcePassword("root");
            t.setDatasourceDriver("com.mysql.cj.jdbc.Driver");
            t.setDatasourceUrl("jdbc:mysql://127.0.0.1:3307/test");
            tenantInfoDao.insert(t);
        }
        long total = tenantInfoDao.selectCount(new QueryWrapper<>());
        assertEquals(5, total, "批量 insert 5 条 → count 应为 5");
        log.info("✅ TenantInfo batch insert+selectCount: count=5");
    }

    // ── Test 3: QueryWrapper eq 查询 + deleteById 闭环 ──

    @Test
    @Order(3)
    void tenantInsert_selectOne_thenDeleteById_shouldCloseLoop() {
        TenantInfo t = new TenantInfo();
        t.setTenantId("tenant-eq-test");
        t.setTenantName("EQ Test Tenant");
        t.setDatasourceUsername("root");
        t.setDatasourcePassword("root");
        t.setDatasourceDriver("com.mysql.cj.jdbc.Driver");
        t.setDatasourceUrl("jdbc:mysql://127.0.0.1:3307/test");
        tenantInfoDao.insert(t);

        // QueryWrapper eq 查
        TenantInfo found = tenantInfoDao.selectOne(
            new QueryWrapper<TenantInfo>().eq("tenant_id", "tenant-eq-test")
        );
        assertNotNull(found, "eq tenant_id 查询应返回非 null");
        assertEquals("EQ Test Tenant", found.getTenantName());

        // deleteById 闭环
        tenantInfoDao.deleteById(found.getId());
        assertNull(tenantInfoDao.selectById(found.getId()), "deleteById 后 selectById 应返回 null");
        log.info("✅ TenantInfo eq 查询 + deleteById 闭环: OK");
    }
}
