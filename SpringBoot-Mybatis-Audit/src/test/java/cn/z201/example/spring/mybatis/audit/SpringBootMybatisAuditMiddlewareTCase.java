package cn.z201.example.spring.mybatis.audit;

import cn.z201.example.spring.mybatis.audit.config.aspect.MonitorAnnotationAspect;
import cn.z201.example.spring.mybatis.audit.factory.AuditLogDataFactory;
import cn.z201.example.spring.mybatis.audit.persistence.dao.BizAuditLogDao;
import cn.z201.example.spring.mybatis.audit.persistence.entity.BizAuditLog;
import cn.z201.example.test.support.BaseMiddlewareTCase;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Audit 审计日志集成测试（L3 MiddlewareTCase）
 *
 * 覆盖：insert 单条 + batchInsert XML foreach + selectCount 回读 + event_type 过滤查询
 */
@Slf4j
@Transactional
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootMybatisAuditMiddlewareTCase extends BaseMiddlewareTCase {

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
    BizAuditLogDao auditLogDao;

    @Autowired
    AuditLogDataFactory auditLogFactory;

    /** 带 @MonitorAnnotation 的 Controller — 直接调用其方法会走 Spring AOP 代理 → 触发切面 */
    @Autowired
    AppApplicationController appApplicationController;

    @BeforeEach
    void reset() {
        auditLogFactory.clear();
        MonitorAnnotationAspect.INTERCEPT_COUNT.set(0);
    }

    private BizAuditLog makeLog(String eventType, String eventTitle) {
        BizAuditLog auditLog = new BizAuditLog();
        auditLog.setEventType(eventType);
        auditLog.setEventTitle(eventTitle);
        auditLog.setEventDescription("集成测试自动生成 — " + eventType);
        auditLog.setEventTime(System.currentTimeMillis());
        auditLog.setOpTraceId("TRACE-" + System.nanoTime());
        auditLog.setUserId(1L);
        return auditLog;
    }

    // ── Test 1: insert 单条 + selectById 回读 ──

    @Test
    @Order(1)
    void insertSingle_thenSelectById_shouldReturnCorrectFields() {
        BizAuditLog auditLog = makeLog("INSERT", "插入 account 表");
        auditLogDao.insert(auditLog);

        BizAuditLog found = auditLogDao.selectById(auditLog.getId());
        assertNotNull(found, "selectById 应返回非 null");
        assertEquals("INSERT", found.getEventType());
        assertEquals("插入 account 表", found.getEventTitle());
        assertEquals(1L, found.getUserId());
        assertNotNull(found.getId(), "主键不应为 null");
        log.info("✅ Audit insert 单条 + selectById: eventType=INSERT");
    }

    // ── Test 2: batchInsert XML foreach 10 条 ──

    @Test
    @Order(2)
    void batchInsert_xml_shouldPersistAll() {
        List<BizAuditLog> batch = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            batch.add(makeLog("SELECT", "查询列表 item-" + i));
        }
        int affected = auditLogDao.batchInsert(batch);
        assertEquals(10, affected, "batchInsert 应返回影响行数 10");

        long total = auditLogDao.selectCount(new QueryWrapper<>());
        assertEquals(10, total, "batchInsert 后 count 应为 10");
        log.info("✅ Audit batchInsert XML: affected=10, count=10");
    }

    // ── Test 3: QueryWrapper eq + like 组合查询 ──

    @Test
    @Order(3)
    void queryWrapper_eqAndLike_shouldFilterByEventTypeAndTitle() {
        // 插 15 条 — 10 条 SELECT + 5 条 UPDATE
        for (int i = 0; i < 10; i++) {
            auditLogDao.insert(makeLog("SELECT", "查询 item-" + i));
        }
        for (int i = 0; i < 5; i++) {
            auditLogDao.insert(makeLog("UPDATE", "更新 account-" + i));
        }

        // eventType=SELECT AND title 包含 "item"
        List<BizAuditLog> result = auditLogDao.selectList(
            new QueryWrapper<BizAuditLog>().eq("event_type", "SELECT").like("event_title", "item")
        );
        assertEquals(10, result.size(), "eq+like 组合应返回 10 条 SELECT 记录");
        // 断言每条 eventType 都对
        for (BizAuditLog l : result) {
            assertEquals("SELECT", l.getEventType());
            assertTrue(l.getEventTitle().contains("item"));
        }
        log.info("✅ Audit QueryWrapper eq+like: 10/10 命中");
    }

    // ── Test 4: SELECT COUNT + INSERT COUNT 分别过滤 ──

    @Test
    @Order(4)
    void selectCount_filteredByEventType_shouldBeCorrect() {
        for (int i = 0; i < 5; i++) {
            auditLogDao.insert(makeLog("DELETE", "删除 item-" + i));
        }

        long deleteCount = auditLogDao.selectCount(new QueryWrapper<BizAuditLog>().eq("event_type", "DELETE"));
        long total = auditLogDao.selectCount(new QueryWrapper<>());
        assertEquals(5, deleteCount, "DELETE 类型 count 应为 5");
        assertEquals(5, total, "总 count 也应为 5");
        log.info("✅ Audit selectCount 过滤: DELETE=5, total=5");
    }

    // ── Test 5: @MonitorAnnotation 切面**实际触发**（防静默失效）──

    @Test
    @Order(5)
    void monitorAnnotationAspect_shouldInterceptControllerMethod() {
        // AppApplicationController.index() 带 @MonitorAnnotation
        // 直接走 Spring 代理调用 → 如果切面正确 weaving，INTERCEPT_COUNT 会 increment
        Object result = appApplicationController.index();

        assertNotNull(result, "Controller.index() 应返回非 null");

        // 🛡️ 防切面静默失效断言：around() 必须被实际触发
        // 如果 execution() 或 @annotation() 包路径写错 → 切面不 weaving → count 永远 0 → FAIL
        assertTrue(MonitorAnnotationAspect.INTERCEPT_COUNT.get() >= 1,
                "@MonitorAnnotation 切面应拦截至少 1 次（around() 未被触发 → execution/@annotation 包路径可能错误）");

        log.info("✅ 切面实际触发验证: INTERCEPT_COUNT={}", MonitorAnnotationAspect.INTERCEPT_COUNT.get());
    }
}
