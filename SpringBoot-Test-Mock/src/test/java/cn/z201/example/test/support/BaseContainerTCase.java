package cn.z201.example.test.support;

import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * L2 ContainerTCase 统一基类。
 *
 * 只统一一件事：@ExtendWith(SpringExtension.class)。
 *
 * 详细设计见 BaseMiddlewareTCase 的说明——L2 与 L3 的区别：
 *   - 不需要 @Transactional（L2 不连 DB）
 *   - 不需要 @BeforeAll 门禁（L2 零中间件依赖）
 *   - 同样不能写 @SpringBootTest（子类自己声明 classes / webEnvironment）
 */
@ExtendWith(SpringExtension.class)
public abstract class BaseContainerTCase {
    // 仅统一 SpringExtension
}
