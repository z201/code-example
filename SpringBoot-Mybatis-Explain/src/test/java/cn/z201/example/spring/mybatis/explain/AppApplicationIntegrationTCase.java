package cn.z201.example.spring.mybatis.explain;

import cn.z201.example.spring.mybatis.explain.dao.AccountDao;
import cn.z201.example.spring.mybatis.explain.entity.Account;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Mybatis-Explain 集成测试
 *
 * 1. 验证 MyBatis-Plus BaseMapper CRUD 可用
 * 2. 验证 MybatisInterceptor 能正常拦截 SELECT 并执行 EXPLAIN（日志观察）
 * 3. 验证大批量 insert + selectCount 数据一致性
 *
 * 前置条件：MySQL 中间件可达（门禁 skip 机制）
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class AppApplicationIntegrationTCase {

    /** 门禁：MySQL 可达性检测 */
    @BeforeAll
    static void gate() {
        String host = System.getProperty("db.host", System.getenv().getOrDefault("MYSQL_HOST", "127.0.0.1"));
        int port = Integer.parseInt(System.getProperty("db.port", "3306"));
        log.info("🔒 门禁检测 DB 可达性: {}:{}", host, port);
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress(host, port), 3000);
            log.info("✅ DB 可达，门禁通过");
        } catch (Exception e) {
            log.warn("⚠️  门禁跳过: DB 不可达 - {}", e.getMessage());
            Assumptions.assumeFalse(true, "门禁跳过: MySQL 不可达 - " + e.getMessage());
        }
    }

    @Autowired
    AccountDao accountDao;

    @Autowired
    JdbcTemplate jdbcTemplate;

    /**
     * 每个测试前清空 account 表 + 重置自增序列
     * 注意：MybatisConfig 配了 BlockAttackInnerInterceptor（防全表删/更新的安全插件），
     * 所以不能用 accountDao.delete(null) — 会被拦截抛 Prohibition of full table deletion
     * 改用 JdbcTemplate 直接执行，绕过 MyBatis-Plus 插件链
     *
     * 自增重置 DB 无关化：
     *   MySQL     → ALTER TABLE account AUTO_INCREMENT = 1
     *   PostgreSQL → ALTER SEQUENCE account_id_seq RESTART WITH 1
     * （测试里 hardcode selectById(1L)/deleteById(1L)，必须确保 insert 从 id=1 开始）
     */
    @BeforeEach
    void truncateTable() {
        jdbcTemplate.execute("DELETE FROM account");
        try {
            String product = jdbcTemplate.getDataSource()
                .getConnection().getMetaData().getDatabaseProductName();
            if (product.contains("MySQL")) {
                jdbcTemplate.execute("ALTER TABLE account AUTO_INCREMENT = 1");
            } else if (product.contains("PostgreSQL")) {
                jdbcTemplate.execute("ALTER SEQUENCE account_id_seq RESTART WITH 1");
            }
        } catch (Exception e) {
            log.warn("⚠️ 重置自增序列失败（不影响测试）: {}", e.getMessage());
        }
    }

    // ── Test 1: 单条 insert 循环 1000 条 + selectCount 验证 ──

    @Test
    @Order(1)
    void insertLoop_1000Rows_shouldPersistAll() {
        int size = 1000;
        long start = System.currentTimeMillis();
        for (int i = 0; i < size; i++) {
            accountDao.insert(TestTool.create());
        }
        long insertElapsed = System.currentTimeMillis() - start;

        long count = accountDao.selectCount(new QueryWrapper<>());
        assertEquals(size, count, "循环 insert 1000 条后 selectCount 应为 1000");
        log.info("✅ 循环 insert 1000 条: {}ms, count={}", insertElapsed, count);
    }

    // ── Test 2: QueryWrapper 单条件查询 + selectOne ──

    @Test
    @Order(2)
    void queryWrapper_eq_shouldReturnOne() {
        // 先插 1 条（id=1，因为表刚清空，自增从 1 开始）
        accountDao.insert(TestTool.create());

        Account found = accountDao.selectOne(
            new QueryWrapper<Account>().eq("id", 1)
        );
        assertNotNull(found, "selectOne id=1 应返回非 null");
        assertEquals(1L, found.getId(), "返回记录的 id 应为 1");
        assertNotNull(found.getUsrName(), "usrName 不应为空");
        assertNotNull(found.getPhoneNumber(), "phoneNumber 不应为空");
        log.info("✅ selectOne id=1: usrName={}, phone={}", found.getUsrName(), found.getPhoneNumber());
    }

    // ── Test 3: selectList with eq + limit ──

    @Test
    @Order(3)
    void selectList_withEqAndLimit_shouldRespectLimit() {
        // 插 20 条 isEnable=true 的记录
        for (int i = 0; i < 20; i++) {
            Account a = TestTool.create();
            a.setIsEnable(true);
            accountDao.insert(a);
        }

        List<Account> list = accountDao.selectList(
            new QueryWrapper<Account>().eq("is_enable", true).last("LIMIT 5")
        );
        assertNotNull(list, "selectList 不应返回 null");
        assertTrue(list.size() <= 5, "加了 LIMIT 5，size 应 ≤ 5 — 实际: " + list.size());
        log.info("✅ selectList eq+limit: size={}", list.size());
    }

    // ── Test 4: MyBatisInterceptor EXPLAIN 验证（间接） ──
    // 拦截器在每个 SELECT 前执行 EXPLAIN，虽然无法直接断言日志输出，
    // 但可以通过确保查询正常返回（不抛异常）来验证拦截器没把查询搞挂

    @Test
    @Order(4)
    void selectAfterInsert_shouldNotBeInterceptedByInterceptor() {
        accountDao.insert(TestTool.create());

        // 这个查询会触发 MybatisInterceptor.intercept → 执行 EXPLAIN → 再执行实际 query
        // 如果拦截器有 bug（比如 EXPLAIN 后忘了 proceed 或异常没被 catch），这里会抛异常
        assertDoesNotThrow(() -> {
            Account found = accountDao.selectOne(new QueryWrapper<Account>().eq("id", 1));
            assertNotNull(found);
        }, "MybatisInterceptor 不应导致查询抛异常");
        log.info("✅ selectOne after EXPLAIN interceptor: OK");
    }

    // ── Test 5: selectCount 数据量一致性 ──

    @Test
    @Order(5)
    void multipleSelects_shouldBeConsistent() {
        // 插 50 条
        for (int i = 0; i < 50; i++) {
            accountDao.insert(TestTool.create());
        }

        long count1 = accountDao.selectCount(new QueryWrapper<>());
        long count2 = accountDao.selectCount(new QueryWrapper<>());
        assertEquals(count1, count2, "两次 selectCount 结果应一致");
        assertEquals(50, count1, "插了 50 条 count 应为 50");

        List<Account> all = accountDao.selectList(new QueryWrapper<>());
        assertEquals(50, all.size(), "selectList size 应等于 selectCount");
        log.info("✅ count 一致性: count={}, list.size={}", count1, all.size());
    }

    // ── Test 6: insert → updateById → selectById 回读验证 ──

    @Test
    @Order(6)
    void insertThenUpdateByIdThenSelectById_shouldReflectUpdate() {
        // 插 1 条
        Account inserted = TestTool.create();
        accountDao.insert(inserted);

        // 修改字段
        String newPhone = "13999990001";
        String newUsrName = "测试用户-Updated";
        Account update = new Account();
        update.setId(1L);
        update.setPhoneNumber(newPhone);
        update.setUsrName(newUsrName);
        boolean updated = accountDao.updateById(update) > 0;
        assertTrue(updated, "updateById 应返回 affected rows > 0");

        // 回读验证
        Account found = accountDao.selectById(1L);
        assertNotNull(found, "selectById(1) 应返回非 null");
        assertEquals(newPhone, found.getPhoneNumber(), "phoneNumber 应更新为 " + newPhone);
        assertEquals(newUsrName, found.getUsrName(), "usrName 应更新为 " + newUsrName);
        log.info("✅ insert→updateById→selectById 回读: phone={}, usrName={}", found.getPhoneNumber(), found.getUsrName());
    }

    // ── Test 7: QueryWrapper 多条件组合 — eq + like ──

    @Test
    @Order(7)
    void queryWrapper_eqAndLike_shouldFilterByTwoConditions() {
        // 插 20 条，一半 name 包含 "张"
        for (int i = 0; i < 10; i++) {
            Account a = TestTool.create();
            a.setIsEnable(true);
            accountDao.insert(a);
        }
        for (int i = 0; i < 10; i++) {
            Account a = TestTool.create();
            a.setIsEnable(true);
            a.setUsrName("张" + a.getUsrName());  // 加前缀 "张"
            accountDao.insert(a);
        }

        // eq + like 组合查询
        // 注意：Jfairy 生成的中国姓名本身可能碰巧包含 "张"，所以命中总数可能 > 10
        // 但加了 "张" 前缀的 10 条肯定能命中（下限 10），上限不超过 20（总共只插了 20 条）
        List<Account> result = accountDao.selectList(
            new QueryWrapper<Account>()
                .eq("is_enable", true)
                .like("usr_name", "张")
        );
        assertTrue(result.size() >= 10 && result.size() <= 20,
            "eq+like 组合应命中加了 '张' 前缀的至少 10 条，size=" + result.size() + " 应在 [10,20]");
        // 验证每条命中记录都符合两个条件（内容断言比数量范围更可靠）
        for (Account a : result) {
            assertTrue(Boolean.TRUE.equals(a.getIsEnable()), "is_enable 应为 true");
            assertTrue(a.getUsrName().contains("张"), "usrName 应包含 '张' — 实际: " + a.getUsrName());
        }
        log.info("✅ QueryWrapper eq+like: size={}", result.size());
    }

    // ── Test 8: selectById 不存在的 id 应返回 null ──

    @Test
    @Order(8)
    void selectById_nonExistentId_shouldReturnNull() {
        // 表刚清空，id=999999 肯定不存在
        Account found = accountDao.selectById(999999L);
        assertNull(found, "selectById(999999) 不存在应返回 null");
        log.info("✅ selectById 不存在的 id 返回 null");
    }

    // ── Test 9: insert → deleteById → selectById null ──

    @Test
    @Order(9)
    void insertThenDeleteById_thenSelectById_shouldBeNull() {
        accountDao.insert(TestTool.create());  // id=1

        // deleteById
        boolean deleted = accountDao.deleteById(1L) > 0;
        assertTrue(deleted, "deleteById(1) 应返回 affected rows > 0");

        // 回读验证已删除
        Account found = accountDao.selectById(1L);
        assertNull(found, "deleteById 后 selectById(1) 应返回 null");
        assertEquals(0, accountDao.selectCount(new QueryWrapper<>()), "表应已空");
        log.info("✅ insert→deleteById→selectById null 闭环: OK");
    }

    // ── Test 10: BlockAttackInnerInterceptor 显式验证 — delete(null) 被拦截抛异常 ──
    // BeforeEach 里注释说了这个拦截器防全表删/更新，但之前只是注释没断言
    // 现在显式 assertThrows 证明拦截器真的在工作

    @Test
    @Order(10)
    void deleteNull_shouldBeBlockedByBlockAttackInterceptor() {
        // 插 1 条，确保不是空表特殊情况
        accountDao.insert(TestTool.create());

        // delete(null) — MyBatis-Plus 会生成 DELETE FROM account（全表删）
        // BlockAttackInnerInterceptor 在 Spring Boot 下被包装层包裹 → 根因仍为 MybatisPlusException
        RuntimeException ex = assertThrows(RuntimeException.class,
            () -> accountDao.delete(null),
            "BlockAttackInnerInterceptor 应拦截 delete(null) 全表删除");
        // 沿 cause 链找 MybatisPlusException（Spring 可能多层包装）
        MybatisPlusException mpEx = null;
        Throwable cur = ex;
        while (cur != null) {
            if (cur instanceof MybatisPlusException) { mpEx = (MybatisPlusException) cur; break; }
            cur = cur.getCause();
        }
        assertNotNull(mpEx, "异常根因应为 MybatisPlusException — 实际根因链: " + ex);
        // 断言消息包含关键字
        String msg = mpEx.getMessage().toLowerCase();
        assertTrue(msg.contains("prohibition") || msg.contains("forbid") || msg.contains("block"),
            "异常消息应包含拦截关键字 — 实际: " + mpEx.getMessage());

        // 表中数据应完整保留（拦截器不是执行后回滚，而是执行前阻止）
        assertEquals(1, accountDao.selectCount(new QueryWrapper<>()), "被拦截后表中数据应完整保留");
        log.info("✅ BlockAttack delete(null) 拦截: {}", ex.getMessage());
    }

    // ── Test 11: selectBatchIds 批量按主键查（BaseMapper 标准方法） ──

    @Test
    @Order(11)
    void selectBatchIds_shouldReturnAllRequestedRecords() {
        // 插 3 条（id=1,2,3）
        accountDao.insert(TestTool.create());
        accountDao.insert(TestTool.create());
        accountDao.insert(TestTool.create());

        // selectBatchIds — BaseMapper 标准方法
        List<Account> found = accountDao.selectBatchIds(Arrays.asList(1L, 2L, 3L));
        assertNotNull(found, "selectBatchIds 不应返回 null");
        assertEquals(3, found.size(), "查 3 个 id 应返回 3 条记录");

        // 验证每条 id 都命中
        Set<Long> foundIds = new java.util.HashSet<>();
        for (Account a : found) {
            foundIds.add(a.getId());
            assertNotNull(a.getUsrName(), "每条 usrName 不应为空");
        }
        assertTrue(foundIds.containsAll(Arrays.asList(1L, 2L, 3L)),
            "selectBatchIds 应包含所有请求的 id — 实际: " + foundIds);

        // 扩展：混合存在 + 不存在的 id（id=999 不存在）— 应只返回存在的
        List<Account> mixed = accountDao.selectBatchIds(Arrays.asList(1L, 999L));
        assertEquals(1, mixed.size(), "存在 + 不存在 id 混合 → 只返回存在的 1 条");

        log.info("✅ selectBatchIds: 3/3 命中 + 混合 id 过滤不存在");
    }
}
