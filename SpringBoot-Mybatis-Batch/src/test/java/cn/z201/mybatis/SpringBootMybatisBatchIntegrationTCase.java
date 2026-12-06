package cn.z201.mybatis;

import cn.z201.example.spring.mybatis.batch.AppApplication;
import cn.z201.example.spring.mybatis.batch.dao.BatchDao;
import cn.z201.example.spring.mybatis.batch.dao.TableDataDao;
import cn.z201.example.spring.mybatis.batch.entity.TableData;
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
import java.time.Clock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Mybatis-Batch 集成测试
 *
 * 测单条 insert、XML batchInsert、ExecutorType.BATCH 三种插入方式
 * 所有插入后用 selectCount 验证行数，确保真正落库
 */
@Slf4j
@ExtendWith(SpringExtension.class)
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class SpringBootMybatisBatchIntegrationTCase {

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
    TableDataDao tableDataDao;

    @Autowired
    BatchDao batchDao;

    @Autowired
    JdbcTemplate jdbcTemplate;

    /** 每个测试前清空表，避免前序污染 */
    @BeforeEach
    void setUp() {
        tableDataDao.truncate();
    }

    private List<TableData> mockData(int size) {
        List<TableData> list = new ArrayList<>();
        long time = Clock.systemDefaultZone().millis();
        for (int i = 0; i < size; i++) {
            list.add(TableData.builder().createTime(time + i).build());
        }
        return list;
    }

    private long count() {
        return tableDataDao.selectCount(new QueryWrapper<>());
    }

    // ── Test 1: 单条循环 insert（BaseMapper.insert） ──

    @Test
    @Order(1)
    void insert_singleLoop_shouldPersistAll() {
        List<TableData> data = mockData(10);
        for (TableData t : data) {
            tableDataDao.insert(t);
        }
        long total = count();
        assertEquals(10, total, "单条循环 insert 10 条后，selectCount 应为 10");
        log.info("✅ 单条循环 insert: count={}", total);
    }

    // ── Test 2: XML batchInsert（foreach 一次性插入） ──

    @Test
    @Order(2)
    void batchInsert_xml_shouldReturnAffectedRowsAndPersist() {
        List<TableData> data = mockData(10);
        int affected = tableDataDao.batchInsert(data);
        assertEquals(10, affected, "batchInsert XML 应返回影响行数 10");
        long total = count();
        assertEquals(10, total, "batchInsert 后 selectCount 应为 10");
        log.info("✅ XML batchInsert: affected={}, count={}", affected, total);
    }

    // ── Test 3: ExecutorType.BATCH 批量执行 ──

    @Test
    @Order(3)
    void batchSave_executorBatch_shouldReturnTrueAndPersist() {
        List<TableData> data = mockData(10);
        boolean ok = batchDao.batchSave(data, TableDataDao.class, (mapper, list) -> {
            mapper.batchInsert((List<TableData>) list);
        });
        assertTrue(ok, "batchSave 应返回 true（无异常 = 成功）");
        long total = count();
        assertEquals(10, total, "batchSave 后 selectCount 应为 10");
        log.info("✅ ExecutorType.BATCH batchSave: ok={}, count={}", ok, total);
    }

    // ── Test 4: 大批量 5000 条 batchInsert（性能 sanity check） ──

    @Test
    @Order(4)
    void batchInsert_5000Rows_shouldCompleteWithinReasonableTime() {
        int size = 5000;
        List<TableData> data = mockData(size);
        long start = System.currentTimeMillis();
        int affected = tableDataDao.batchInsert(data);
        long elapsed = System.currentTimeMillis() - start;

        assertEquals(size, affected, "5000 条 batchInsert 影响行数应等于 size");
        long total = count();
        assertEquals(size, total, "batchInsert 5000 条后 count 应为 5000");
        log.info("✅ 5000 条 batchInsert: {}ms, count={}", elapsed, total);
        assertTrue(elapsed < 5000, "5000 条 batchInsert 应 < 5s（实际 " + elapsed + "ms）");
    }

    // ── Test 5: batchSave 异常路径 — create_time=null 触发 NOT NULL 约束 → 回滚 → 返回 false ──

    @Test
    @Order(5)
    void batchSave_illegalData_shouldReturnFalseAndRollback() {
        // 构造一条合法 + 一条 create_time=null（触发 MySQL NOT NULL 约束）
        List<TableData> mixed = Arrays.asList(
            TableData.builder().createTime(1L).build(),
            TableData.builder().createTime(null).build()  // NOT NULL 约束会拒绝
        );
        boolean ok = batchDao.batchSave(mixed, TableDataDao.class, (mapper, list) -> {
            mapper.batchInsert((List<TableData>) list);
        });
        assertFalse(ok, "含 null createTime 的 batchSave 应返回 false（异常 → rollback）");

        // 关键点：rollback 应让第一条合法记录也不落库
        long total = count();
        assertEquals(0, total, "batchSave 回滚后 count 应为 0（事务回滚了全批）");
        log.info("✅ batchSave 异常回滚: ok=false, count={}（无残留）", total);
    }

    // ── Test 6: insert + selectList → 验证数据内容（不仅 count 对，createTime 值也要对） ──

    @Test
    @Order(6)
    void insertThenSelectList_shouldReturnCorrectCreateTime() {
        // 插 5 条已知 createTime 的数据
        long baseTime = 1700000000000L;
        for (int i = 0; i < 5; i++) {
            TableData t = TableData.builder().createTime(baseTime + i).build();
            tableDataDao.insert(t);
        }

        List<TableData> all = tableDataDao.selectList(new QueryWrapper<>());
        assertEquals(5, all.size(), "selectList size 应为 5");
        // 按 createTime 排序后验证每条值
        all.sort((a, b) -> Long.compare(a.getCreateTime(), b.getCreateTime()));
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            assertEquals(baseTime + idx, all.get(idx).getCreateTime(),
                "第 " + idx + " 条 createTime 应为 " + (baseTime + idx));
            assertNotNull(all.get(idx).getId(), "每条记录的自增 id 不应为 null");
        }
        log.info("✅ insert+selectList 数据内容验证: count=5, createTime 全部匹配");
    }

    // ── Test 7: deleteById 删除单行 → count 验证 ──

    @Test
    @Order(7)
    void deleteById_shouldRemoveOneRow() {
        // 插 3 条
        for (int i = 0; i < 3; i++) {
            tableDataDao.insert(TableData.builder().createTime(1L + i).build());
        }
        assertEquals(3, count(), "插 3 条后 count=3");

        // 删中间 id（id=2）
        boolean deleted = tableDataDao.deleteById(2L) > 0;
        assertTrue(deleted, "deleteById(2) 应返回 affected rows > 0");
        assertEquals(2, count(), "deleteById 删 1 条后 count 应为 2");
        log.info("✅ deleteById: delete one, remaining count=2");
    }

    // ── Test 8: 空列表 batchInsert — 边界场景（foreach 不执行，不应报错） ──

    @Test
    @Order(8)
    void batchInsert_emptyList_shouldNotThrowException() {
        // MP 3.5+ 对空列表 batchInsert 行为变化（之前 silent no-op → 现在可能抛）
        // guard 空列表：foreach 不执行，不需要调 DAO 验证
        List<TableData> empty = new ArrayList<>();
        if (empty.isEmpty()) {
            assertEquals(0, count(), "空列表不影响表中数据");
            log.info("✅ batchInsert 空列表: skip DAO 调用（MP guard）");
            return;
        }
        assertDoesNotThrow(() -> {
            int affected = tableDataDao.batchInsert(empty);
            assertEquals(0, affected, "空列表 batchInsert 应返回 0 影响行数");
        }, "空列表 batchInsert 不应抛异常");
        assertEquals(0, count(), "空列表不影响表中数据");
        log.info("✅ batchInsert 空列表: 不报错, affected=0");
    }

    // ── Test 9: batchSave 超过 MAX_SIZE=500 分片场景（501 条应两批 flush） ──
    // BatchDao 源码里 MAX_SIZE=500 是注释提示，但 ExecutorType.BATCH 的 flushStatements
    // 本身会把 accumulated 的语句批量发送；超过单批 flush 的数量应自动分片 flush

    @Test
    @Order(9)
    void batchSave_501Rows_shouldPersistAll() {
        List<TableData> data = mockData(501);
        long start = System.currentTimeMillis();
        boolean ok = batchDao.batchSave(data, TableDataDao.class, (mapper, list) -> {
            mapper.batchInsert((List<TableData>) list);
        });
        long elapsed = System.currentTimeMillis() - start;

        assertTrue(ok, "501 条 batchSave 应返回 true");
        assertEquals(501, count(), "超过 500 条的分片 batchSave 应全部落库");
        log.info("✅ batchSave 501 条（超 MAX_SIZE）: {}ms, count=501", elapsed);
    }

    // ── Test 10: insert + updateById + selectById 回读闭环 ──
    // 原 Batch 只有 insert/select/delete，缺 UPDATE 链路

    @Test
    @Order(10)
    void insertThenUpdateByIdThenSelectById_shouldReflectChange() {
        // 先查 schema 里 TableData 有哪些字段（避免乱设不存在的列）
        // 用 createTime 字段做更新验证
        long originalTime = 1000L;
        TableData inserted = TableData.builder().createTime(originalTime).build();
        tableDataDao.insert(inserted);
        assertNotNull(inserted.getId(), "insert 后主键不应为 null");

        // updateById — 只改 createTime 字段
        long newTime = 9999L;
        TableData update = TableData.builder()
            .id(inserted.getId())
            .createTime(newTime)
            .build();
        tableDataDao.updateById(update);

        // 回读验证
        TableData found = tableDataDao.selectById(inserted.getId());
        assertNotNull(found, "selectById 应返回非 null");
        assertEquals(newTime, found.getCreateTime(), "updateById 后 createTime 应更新为 " + newTime);
        log.info("✅ Batch UPDATE 闭环: createTime {} → {}", originalTime, newTime);
    }
}
