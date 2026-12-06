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
import org.springframework.test.context.junit.jupiter.SpringExtension;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Clock;
import java.util.ArrayList;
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
        String host = System.getProperty("mysql.host", "127.0.0.1");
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
    TableDataDao tableDataDao;

    @Autowired
    BatchDao batchDao;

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
}
