package cn.z201.example.transaction;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * SpringBoot-Transaction 事务传播行为演示模块
 *
 * 核心场景：
 * 1. REQUIRED — 嵌套调用加入现有事务，整体失败回滚
 * 2. REQUIRES_NEW — 嵌套调用开独立事务，内外事务互不影响
 * 3. NESTED — 保存点回滚
 * 4. 同类内部调用 @Transactional 失效（AOP 代理不生效）
 * 5. rollbackFor — checked exception 默认不回滚
 * 6. readOnly — 只读事务防误写
 */
@MapperScan("cn.z201.example.transaction.dao")
@SpringBootApplication
public class AppApplication {
    public static void main(String[] args) {
        SpringApplication.run(AppApplication.class, args);
    }
}
