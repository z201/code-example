package cn.z201.example.transaction.service;

import cn.z201.example.transaction.dao.OrderItemDao;
import cn.z201.example.transaction.entity.OrderItem;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 订单明细服务 — 演示不同传播行为对内部事务的影响
 *
 * 关键：这个类必须是独立 Bean（不是内部类），AOP 代理才能正确拦截
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderItemService {

    private final OrderItemDao orderItemDao;

    // ── REQUIRES_NEW：独立事务，不受外层事务影响 ──

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public OrderItem insertItemRequiresNew(Long orderId, String productName,
                                           int quantity, BigDecimal price) {
        OrderItem item = buildItem(orderId, productName, quantity, price);
        orderItemDao.insert(item);
        log.info("✅ OrderItemService.REQUIRES_NEW 插入 item: id={}, orderId={}", item.getId(), orderId);
        return item;
    }

    // ── NESTED：保存点回滚 — 内部异常只回滚保存点 ──

    @Transactional(propagation = Propagation.NESTED)
    public OrderItem insertItemNested(Long orderId, String productName,
                                      int quantity, BigDecimal price,
                                      boolean shouldFail) {
        OrderItem item = buildItem(orderId, productName, quantity, price);
        orderItemDao.insert(item);
        log.info("✅ OrderItemService.NESTED 插入 item: id={}", item.getId());

        if (shouldFail) {
            log.warn("💥 NESTED item 触发失败 → 回滚到保存点");
            throw new RuntimeException("模拟业务异常 — NESTED 保存点回滚");
        }
        return item;
    }

    // ── REQUIRED（默认）：加入外层事务 ──

    @Transactional(propagation = Propagation.REQUIRED)
    public OrderItem insertItemRequired(Long orderId, String productName,
                                        int quantity, BigDecimal price) {
        OrderItem item = buildItem(orderId, productName, quantity, price);
        orderItemDao.insert(item);
        log.info("✅ OrderItemService.REQUIRED 插入 item: id={}", item.getId());
        return item;
    }

    // ── NOT_SUPPORTED：挂起外层事务，非事务执行 ──

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public OrderItem insertItemNotSupported(Long orderId, String productName,
                                            int quantity, BigDecimal price) {
        OrderItem item = buildItem(orderId, productName, quantity, price);
        orderItemDao.insert(item);
        log.info("✅ OrderItemService.NOT_SUPPORTED 插入 item: id={}（无事务）", item.getId());
        return item;
    }

    private OrderItem buildItem(Long orderId, String productName,
                                int quantity, BigDecimal price) {
        OrderItem item = new OrderItem();
        item.setOrderId(orderId);
        item.setProductName(productName);
        item.setQuantity(quantity);
        item.setPrice(price);
        return item;
    }

    // ── 查询辅助 ──

    public long countByOrderId(Long orderId) {
        return orderItemDao.selectCount(new QueryWrapper<OrderItem>().eq("order_id", orderId));
    }

    public long count() {
        return orderItemDao.selectCount(new QueryWrapper<>());
    }
}
