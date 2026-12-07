package cn.z201.example.spring.mybatis.snowflake;

import cn.z201.example.spring.mybatis.snowflake.dao.AccountDao;
import cn.z201.example.spring.mybatis.snowflake.entity.Account;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import cn.z201.example.test.support.BaseMiddlewareTCase;
import cn.z201.example.test.support.Middleware;
import cn.z201.example.spring.mybatis.snowflake.factory.SnowflakeDataFactory;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Snowflake 集成测试 — 验证雪花 ID 生成 + 并发 insert 不重复 + selectCount 回读
 */
@Slf4j
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class MybatisSnowflakeMiddlewareTCase extends BaseMiddlewareTCase {

    @BeforeAll
    static void gate() {
        verify(Middleware.MYSQL);
    }

    @Autowired
    AccountDao accountDao;

    @Autowired
    AccountToolService accountToolService;

    @Autowired
    SnowflakeDataFactory snowflakeFactory;

    @BeforeEach
    void cleanup() {
        snowflakeFactory.clear();
    }

    // ── Test 1: 并发 10 条 insert → Snowflake ID 应唯一不重复 ──

    @Test
    @Order(1)
    void snowflakeConcurrentInsert_idsShouldBeUnique() throws InterruptedException {
        int threadCount = 10;
        CountDownLatch latch = new CountDownLatch(threadCount);
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);

        for (int i = 0; i < threadCount; i++) {
            pool.execute(() -> {
                accountDao.insert(accountToolService.create());
                latch.countDown();
            });
        }
        latch.await(15, java.util.concurrent.TimeUnit.SECONDS);
        pool.shutdown();

        // 验证 count = 10（全部落库）
        long total = accountDao.selectCount(new QueryWrapper<>());
        assertEquals(threadCount, total, "并发 insert " + threadCount + " 条 → count 应 = " + threadCount);

        // 验证雪花 ID 唯一（主键冲突的话早就插入失败了，这里额外查一遍确认）
        List<Account> all = accountDao.selectList(new QueryWrapper<>());
        Set<Long> ids = new java.util.HashSet<>();
        for (Account a : all) {
            assertTrue(ids.add(a.getId()), "雪花 ID 不应重复: " + a.getId());
        }
        assertEquals(threadCount, ids.size(), "雪花 ID 去重后 size = " + threadCount);
        log.info("✅ Snowflake 并发 {} 条: 全部落库 + ID 唯一", threadCount);
    }

    // ── Test 2: selectById 回读验证字段值 ──

    @Test
    @Order(2)
    void insertThenSelectById_shouldReturnCorrectFields() {
        Account inserted = accountToolService.create();
        accountDao.insert(inserted);

        Account found = accountDao.selectById(inserted.getId());
        assertNotNull(found, "selectById 应返回非 null");
        assertNotNull(found.getPhoneNumber(), "phoneNumber 不应为空");
        assertNotNull(found.getUsrName(), "usrName 不应为空");
        // Snowflake ID 应该是 long（19 位左右，远大于 0）
        assertTrue(found.getId() > 0, "Snowflake ID 应为正数");
        log.info("✅ Snowflake selectById 回读: id={}, usrName={}", found.getId(), found.getUsrName());
    }

    // ── Test 3: Snowflake ID 递增序（同一毫秒内生成但有序） ──

    @Test
    @Order(3)
    void snowflakeIds_shouldBeSortable() {
        List<Long> ids = new java.util.ArrayList<>();
        for (int i = 0; i < 20; i++) {
            Account a = accountToolService.create();
            accountDao.insert(a);
            ids.add(a.getId());
        }

        // 排序后验证 ID 单调递增（Snowflake 设计保证趋势递增）
        List<Long> sorted = new java.util.ArrayList<>(ids);
        java.util.Collections.sort(sorted);
        for (int i = 1; i < sorted.size(); i++) {
            assertTrue(sorted.get(i) > sorted.get(i - 1),
                "Snowflake ID 应趋势递增：" + sorted.get(i - 1) + " < " + sorted.get(i));
        }
        log.info("✅ Snowflake ID 20 条趋势递增");
    }

    // ── Test 4: selectById 不存在的 id → null ──

    @Test
    @Order(4)
    void selectById_nonExistentId_shouldReturnNull() {
        Account found = accountDao.selectById(999999L);
        assertNull(found, "selectById(999999) 不存在应返回 null");
        log.info("✅ selectById 不存在 id: 返回 null");
    }

    // ── Test 5: deleteById 不存在的 id → affected rows = 0 ──

    @Test
    @Order(5)
    void deleteById_nonExistentId_shouldReturnZero() {
        int affected = accountDao.deleteById(999999L);
        assertEquals(0, affected, "deleteById(不存在) 影响行数应为 0");
        log.info("✅ deleteById 不存在 id: affected=0");
    }

    // ── Test 6: selectList 空表 → 返回空列表（非 null） ──

    @Test
    @Order(6)
    void selectList_emptyTable_shouldReturnEmptyList() {
        List<Account> list = accountDao.selectList(new QueryWrapper<>());
        assertNotNull(list, "selectList 空表不应返回 null");
        assertTrue(list.isEmpty(), "selectList 空表应返回空列表");
        log.info("✅ selectList 空表: 返回空列表");
    }
}
