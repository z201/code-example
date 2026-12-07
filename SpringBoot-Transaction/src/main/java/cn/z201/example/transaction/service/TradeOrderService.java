package cn.z201.example.transaction.service;

import cn.z201.example.transaction.dao.TradeOrderDao;
import cn.z201.example.transaction.entity.TradeOrder;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 订单主服务 — @Transactional 外层入口
 *
 * 关键演示点：
 * 1. 类级 @Transactional(propagation = REQUIRED) 是默认值
 * 2. 方法级 @Transactional(rollbackFor = Exception.class) 覆盖类级
 * 3. 同类内部调用 @Transactional 方法 — AOP 代理失效（self-invocation 陷阱）
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.REQUIRED)  // 默认传播行为
public class TradeOrderService {

    private final TradeOrderDao tradeOrderDao;
    private final OrderItemService orderItemService;

    // ── 场景 1：正常创建订单（外部 REQUIRED + 内部 REQUIRED → 同一事务） ──

    public TradeOrder createOrder(String orderNo, BigDecimal totalAmount) {
        TradeOrder order = new TradeOrder();
        order.setOrderNo(orderNo);
        order.setTotalAmount(totalAmount);
        order.setStatus("CREATED");
        order.setCreateTime(System.currentTimeMillis());
        tradeOrderDao.insert(order);
        log.info("✅ TradeOrderService 创建订单: id={}, orderNo={}", order.getId(), orderNo);
        return order;
    }

    // ── 场景 2：外部 REQUIRED + 内部 REQUIRES_NEW — 内部独立事务 ──
    //    外层回滚 → 内部不回滚（独立提交）；内部回滚 → 外层不受影响

    public TradeOrder createOrderWithRequiresNewItems(String orderNo, BigDecimal totalAmount,
                                                 String productName, int quantity, BigDecimal price) {
        TradeOrder order = createOrder(orderNo, totalAmount);

        // REQUIRES_NEW：开独立事务 — 即使外层回滚，item 也会保留
        orderItemService.insertItemRequiresNew(order.getId(), productName, quantity, price);
        return order;
    }

    // ── 场景 3：外部 REQUIRED + 内部 NESTED — 保存点回滚 ──
    //    内部异常回滚到保存点，外层事务仍可继续提交

    public TradeOrder createOrderWithNestedItems(String orderNo, BigDecimal totalAmount,
                                            String productName, int quantity, BigDecimal price,
                                            boolean itemShouldFail) {
        TradeOrder order = createOrder(orderNo, totalAmount);

        try {
            // NESTED：保存点 — item 失败只回滚到保存点，order 不受影响
            orderItemService.insertItemNested(order.getId(), productName, quantity, price, itemShouldFail);
        } catch (RuntimeException ex) {
            log.warn("⚠️ NESTED item 失败，但 order 已创建（保存点回滚）: {}", ex.getMessage());
            // catch 后 order 仍可提交
        }
        return order;
    }

    // ── 场景 4：rollbackFor — checked exception 默认不回滚 ──

    @Transactional(rollbackFor = Exception.class)  // 关键：覆盖默认 RuntimeException 才回滚
    public void createOrderWithCheckedExceptionRollback(String orderNo) throws Exception {
        TradeOrder order = createOrder(orderNo, BigDecimal.ONE);
        // 抛 checked exception — 如果不 rollbackFor = Exception.class，order 不会被回滚
        throw new Exception("模拟 checked exception — rollbackFor = Exception.class 才回滚");
    }

    // ── 场景 5：同类内部调用 @Transactional 失效 ──
    //    this.callTransactional() → 不走 AOP 代理 → propagation 配置不生效

    public void outerMethod_selfInvocation() {
        // ❌ 陷阱：同类内部调用 @Transactional 方法 — 代理绕过！
        this.innerTransactionalMethod();
        log.info("⚠️ innerTransactionalMethod() 在同类内部被调用 → @Transactional NOT 生效");
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)  // 这个注解对外层调用不生效！
    public void innerTransactionalMethod() {
        log.info("innerTransactionalMethod() — 如果是同类内部调用，这里没有独立事务");
    }

    // ── 查询辅助 ──

    public long count() {
        return tradeOrderDao.selectCount(new QueryWrapper<>());
    }

    public boolean existsOrderNo(String orderNo) {
        return tradeOrderDao.selectCount(new QueryWrapper<TradeOrder>().eq("order_no", orderNo)) > 0;
    }
}
