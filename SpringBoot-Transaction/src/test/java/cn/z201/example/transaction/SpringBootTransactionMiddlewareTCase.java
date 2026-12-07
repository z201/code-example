package cn.z201.example.transaction;

import cn.z201.example.test.support.BaseMiddlewareTCase;
import cn.z201.example.test.support.Middleware;
import cn.z201.example.transaction.dao.TradeOrderDao;
import cn.z201.example.transaction.dao.OrderItemDao;
import cn.z201.example.transaction.entity.TradeOrder;
import cn.z201.example.transaction.factory.TransactionDataFactory;
import cn.z201.example.transaction.service.OrderItemService;
import cn.z201.example.transaction.service.TradeOrderService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Transaction 集成测试（L3 MiddlewareTCase）
 *
 * 覆盖：@Transactional 传播行为全场景 + 回滚边界 + AOP 代理陷阱
 *
 * 前置条件：MySQL 中间件可达
 * 运行方式：
 *   run-integration.sh --module SpringBoot-Transaction
 */
@Slf4j
@SpringBootTest(classes = AppApplication.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)  // @Order 注解决定执行顺序
public class SpringBootTransactionMiddlewareTCase extends BaseMiddlewareTCase {

    /** 显式 Logger — 绕过父类 AbstractMiddlewareHealthCheck 的 private log 冲突 */
    private static final Logger logger = LoggerFactory.getLogger(SpringBootTransactionMiddlewareTCase.class);

    @BeforeAll
    static void gate() {
        verify(Middleware.MYSQL);
    }

    // ── Bean 注入 ──

    @Autowired
    TradeOrderService tradeOrderService;

    @Autowired
    OrderItemService orderItemService;

    @Autowired
    TradeOrderDao tradeOrderDao;

    @Autowired
    OrderItemDao orderItemDao;

    @Autowired
    TransactionDataFactory transactionFactory;

    @Autowired
    TransactionTemplate transactionTemplate;

    @BeforeEach
    void cleanup() {
        transactionFactory.clear();
    }

    // ════════════════════════════════════════════════════════════════════
    // 场景 1：正常 REQUIRED — 外层 REQUIRED + 内部 REQUIRES_NEW（独立事务）
    // ════════════════════════════════════════════════════════════════════

    @Test
    @Order(1)
    void requiredWithRequiresNew_success() {
        TradeOrder order = tradeOrderService.createOrderWithRequiresNewItems(
                "ORD-REQ-001", new BigDecimal("99.99"),
                "iPhone 15", 1, new BigDecimal("99.99"));

        assertTrue(order.getId() > 0, "order 应成功插入");
        assertEquals(1, transactionFactory.countOrder(), "应有 1 条 order");
        assertEquals(1, transactionFactory.countOrderItem(), "应有 1 条 item（独立事务提交）");
        logger.info("✅ 场景1 REQUIRES_NEW 正常: order + item 都保留");
    }

    // ════════════════════════════════════════════════════════════════════
    // 场景 2：REQUIRED — 外层回滚整体回滚，但 NOT_SUPPORTED item 在事务外存活
    // ════════════════════════════════════════════════════════════════════

    @Test
    @Order(2)
    void requiredRollback_notSupportedSurvives() {
        transactionTemplate.execute((status) -> {
            TradeOrder order = tradeOrderService.createOrder("ORD-REQ-FAIL", new BigDecimal("50.00"));
            assertTrue(order.getId() > 0);

            // NOT_SUPPORTED：挂起外层事务，item 在事务外执行（自动 commit）
            orderItemService.insertItemNotSupported(
                    order.getId(), "耳机", 2, new BigDecimal("25.00"));

            status.setRollbackOnly();  // 标记外层事务回滚
            logger.info("💥 外层 REQUIRED 标记回滚");
            return null;
        });

        assertEquals(0, transactionFactory.countOrder(), "外层回滚 → order 被回滚");
        // NOT_SUPPORTED 在事务外 → item 自动 commit，外层回滚不影响它
        assertEquals(1, transactionFactory.countOrderItem(),
                "NOT_SUPPORTED item 在事务外 → 应保留（外层回滚不影响）");
        logger.info("✅ 场景2 REQUIRED外层回滚: order 被回滚 + NOT_SUPPORTED item 存活");
    }

    // ════════════════════════════════════════════════════════════════════
    // 场景 3：NESTED — 保存点回滚，外层不受影响
    //   内部 item 抛 RuntimeException → 保存点回滚 → 外层 order 正常提交
    // ════════════════════════════════════════════════════════════════════

    @Test
    @Order(3)
    void nested_savepointRollback() {
        TradeOrder order = tradeOrderService.createOrderWithNestedItems(
                "ORD-NESTED-001", new BigDecimal("100.00"),
                "MacBook", 1, new BigDecimal("100.00"),
                true  // shouldFail=true → 触发 item RuntimeException
        );

        assertTrue(order.getId() > 0, "order 应成功创建（外层事务提交）");
        assertEquals(1, transactionFactory.countOrder(), "order 保留（未回滚）");
        assertEquals(0, transactionFactory.countOrderItem(),
                "NESTED item 异常 → 保存点回滚 → item 被回滚");
        logger.info("✅ 场景3 NESTED保存点回滚: order 保留 + item 被回滚");
    }

    // ════════════════════════════════════════════════════════════════════
    // 场景 4：rollbackFor — checked exception 默认不回滚
    //   rollbackFor = Exception.class 覆盖默认 RuntimeException 才回滚
    // ════════════════════════════════════════════════════════════════════

    @Test
    @Order(4)
    void rollbackFor_checkedExceptionRollback() {
        assertThrows(Exception.class, () -> {
            tradeOrderService.createOrderWithCheckedExceptionRollback("ORD-ROLLBACK-001");
        }, "应抛 checked exception");

        // rollbackFor = Exception.class → checked exception 也回滚
        assertEquals(0, transactionFactory.countOrder(),
                "checked exception + rollbackFor=Exception → order 应被回滚");
        logger.info("✅ 场景4 rollbackFor=Exception: checked exception 也回滚");
    }

    // ════════════════════════════════════════════════════════════════════
    // 场景 5：REQUIRES_NEW — 内部独立事务，内部失败外层不回滚
    //   关键：Service 方法在同一事务内调 REQUIRES_NEW → 实际上是同一事务
    //   真正独立需要编程式 TransactionTemplate 嵌套
    // ════════════════════════════════════════════════════════════════════

    @Test
    @Order(5)
    void requiresNew_innerFail_outerSurvives() {
        // 编程式 TransactionTemplate 模拟 REQUIRES_NEW 内部异常
        // 外层 REQUIRED 事务 + 内部 REQUIRES_NEW 抛异常
        try {
            transactionTemplate.execute((outerStatus) -> {
                TradeOrder order = tradeOrderService.createOrder("ORD-RN-001", new BigDecimal("77.00"));
                assertTrue(order.getId() > 0, "外层 order 应成功");

                // ⚠️ 关键：直接 DAO insert（不用 orderItemService.insertItemRequiresNew）
                // 因为 Service 层的 REQUIRES_NEW + 这里编程式 REQUIRES_NEW = 两层嵌套，
                // 最内层 DAO 会在独立事务先 commit → 中间层 rollback 管不了
                TransactionTemplate innerTx = new TransactionTemplate(transactionTemplate.getTransactionManager());
                innerTx.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
                try {
                    innerTx.execute((innerStatus) -> {
                        // 直接 DAO insert — 不走 Service 层 REQUIRES_NEW，避免两层嵌套
                        cn.z201.example.transaction.entity.OrderItem item = new cn.z201.example.transaction.entity.OrderItem();
                        item.setOrderId(order.getId());
                        item.setProductName("手机壳");
                        item.setQuantity(1);
                        item.setPrice(new BigDecimal("77.00"));
                        orderItemDao.insert(item);
                        throw new RuntimeException("模拟 REQUIRES_NEW 内部异常");
                    });
                } catch (RuntimeException ignore) {
                    // 内部 REQUIRES_NEW 异常 → 内部事务回滚，外部继续
                }

                return null;
            });
        } catch (RuntimeException ignore) {
            // 外层不应受影响
        }

        assertEquals(1, transactionFactory.countOrder(), "外层 REQUIRED 不受内部影响 → order 保留");
        assertEquals(0, transactionFactory.countOrderItem(),
                "REQUIRES_NEW 内部异常 → 内部事务回滚 → item 被回滚");
        logger.info("✅ 场景5 REQUIRES_NEW内部异常: 外层 order 保留 + 内部 item 回滚");
    }

    // ════════════════════════════════════════════════════════════════════
    // 场景 6：同类内部调用 @Transactional 失效（AOP 代理不拦截 self-invocation）
    // ════════════════════════════════════════════════════════════════════

    @Test
    @Order(6)
    void selfInvocation_proxyBypass() {
        long before = transactionFactory.countOrder();
        tradeOrderService.outerMethod_selfInvocation();
        long after = transactionFactory.countOrder();

        assertEquals(before, after, "self-invocation 不应产生 DB 副作用");
        logger.info("✅ 场景6 self-invocation陷阱已验证");
    }

    // ════════════════════════════════════════════════════════════════════
    // 场景 7：空表 selectList → 空列表（非 null）— MyBatis-Plus 边界
    // ════════════════════════════════════════════════════════════════════

    @Test
    @Order(7)
    void emptyTable_selectReturnsEmpty() {
        assertEquals(0, tradeOrderDao.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>()).size());
        assertEquals(0, orderItemDao.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>()).size());
        logger.info("✅ 场景7 空表 selectList → 空列表");
    }
}
