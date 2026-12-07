package cn.z201.example.transaction.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 订单主表 — 用于演示 @Transactional 嵌套传播行为
 *
 * CREATE TABLE t_order (
 *   id            BIGINT AUTO_INCREMENT PRIMARY KEY,
 *   order_no      VARCHAR(64) NOT NULL UNIQUE,
 *   total_amount  DECIMAL(12,2) NOT NULL DEFAULT 0,
 *   status        VARCHAR(16) NOT NULL DEFAULT 'CREATED',
 *   create_time   BIGINT NOT NULL
 * );
 */
@Data
@TableName("t_order")
public class TradeOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private java.math.BigDecimal totalAmount;

    /** CREATED / PAID / CANCELED */
    private String status;

    private Long createTime;
}
