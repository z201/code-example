package cn.z201.example.transaction.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 订单明细 — 与 Order 一对多
 *
 * CREATE TABLE t_order_item (
 *   id          BIGINT AUTO_INCREMENT PRIMARY KEY,
 *   order_id    BIGINT NOT NULL,
 *   product_name VARCHAR(128) NOT NULL,
 *   quantity    INT NOT NULL,
 *   price       DECIMAL(12,2) NOT NULL
 * );
 */
@Data
@TableName("t_order_item")
public class OrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private String productName;

    private Integer quantity;

    private BigDecimal price;
}
