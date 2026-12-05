# SpringBoot-Test-Mock

## 说明
演示 Spring Boot 测试中的 Mock 技术栈：@MockBean 替代真实 Repository、@WebMvcTest 切片测试 Controller、@DataJpaTest 切片测试持久层、@SpringBootTest 集成测试。业务场景是查询 MySQL 和 Redis 版本号，通过不同层级的测试类展示隔离测试策略。

## 核心类
| 类名 | 职责 |
|------|------|
| AppController | REST 入口，version/{clazz} 返回 MySQL/Redis 版本 |
| AppServiceI / AppServiceImpl | 服务层，组合 MySQL 和 Redis 版本查询 |
| MysqlVersionRepository | MySQL 版本仓库 |
| RedisVersionRepository | Redis 版本仓库 |
| RedisConfig | RedisTemplate 配置 |

## 依赖中间件
- MySQL（Docker-Compose-Mysql）
- Redis（Docker-Compose-Redis）

## 快速运行
```bash
# 起中间件（集成测试需要）
cd ../Docker-Compose-Mysql && docker compose up -d
cd ../Docker-Compose-Redis && docker compose up -d
# 运行所有测试
mvn test -Pdev
# 只跑切片单元测试（不需要中间件）
mvn test -Dtest=AppControllerTest -Pdev
# 运行集成测试（需要中间件）
mvn test -Dtest=AppApplicationTest -Pdev
```

## 关键代码路径
- Service: src/main/java/.../AppServiceImpl.java
- Controller 测试: src/test/java/.../AppControllerTest.java（@WebMvcTest）
- Mock 测试: src/test/java/.../AppServiceITest.java（@MockBean）
