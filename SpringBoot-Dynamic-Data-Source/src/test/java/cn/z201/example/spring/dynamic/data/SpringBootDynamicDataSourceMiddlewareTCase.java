package cn.z201.example.spring.dynamic.data;

import cn.z201.example.spring.dynamic.data.dao.TenantInfoDao;
import cn.z201.example.spring.dynamic.data.entity.TenantInfo;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetSocketAddress;
import java.net.Socket;

import cn.z201.example.test.support.BaseMiddlewareTCase;
import cn.z201.example.test.support.Middleware;
import cn.z201.example.spring.dynamic.data.factory.TenantDataFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Dynamic-Data-Source 集成测试
 *
 * 原 test 在 BeforeEach 里动态 CREATE DATABASE（硬编码密码 + ${db} 模板未 eval）— 这是危险设计。
 * 改为测 run-integration.sh mysql-init-all.sql 已建好的 docker_dynamic_data 库上的 tenant_info 表 CRUD。
 */
@Slf4j
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootDynamicDataSourceMiddlewareTCase extends BaseMiddlewareTCase {

    @BeforeAll
    static void gate() {
        verify(Middleware.MYSQL);
    }

    @Autowired
    TenantInfoDao tenantInfoDao;

    @Autowired
    TenantDataFactory tenantFactory;

    @BeforeEach
    void cleanup() {
        tenantFactory.clear();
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

    // ── Test 4: selectById 不存在的 id → null ──

    @Test
    @Order(4)
    void selectById_nonExistentId_shouldReturnNull() {
        TenantInfo found = tenantInfoDao.selectById(999999L);
        assertNull(found, "selectById(999999) 不存在应返回 null");
        log.info("✅ selectById 不存在 id: 返回 null");
    }

    // ── Test 5: deleteById 不存在的 id → affected rows = 0 ──

    @Test
    @Order(5)
    void deleteById_nonExistentId_shouldReturnZero() {
        int affected = tenantInfoDao.deleteById(999999L);
        assertEquals(0, affected, "deleteById(不存在) 影响行数应为 0");
        log.info("✅ deleteById 不存在 id: affected=0");
    }

    // ── Test 6: updateById 不存在的 id → affected rows = 0 ──

    @Test
    @Order(6)
    void updateById_nonExistentId_shouldReturnZero() {
        TenantInfo update = new TenantInfo();
        update.setId(999999L);
        update.setTenantName("ghost-update");
        int affected = tenantInfoDao.updateById(update);
        assertEquals(0, affected, "updateById(不存在) 影响行数应为 0");
        log.info("✅ updateById 不存在 id: affected=0");
    }
}
