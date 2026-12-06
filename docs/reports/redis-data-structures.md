# Redis 高级数据结构技术组件调研报告

> **文档类型**：场景报告 · **调研日期**：2026-12-06
> **代码范围**：SpringBoot-Redis-Bloom · SpringBoot-Redis-Geo · SpringBoot-Redis-Scan
> **SOP 配套**：`test-env/scripts/run-integration.sh --module <模块名>`
> **可复现性**：✅

---

## 一、术语表

| 术语 | 全称 / 定义 | 语境 |
|------|------------|------|
| BloomFilter | 布隆过滤器 | 概率性数据结构，判断元素可能在/肯定不在 |
| MurmurHash3 | 非加密哈希算法 | BloomFilter 的哈希函数 |
| GeoHash | Redis 地理位置内部编码 | 经纬度压缩到 ZSet score |
| SCAN | Redis 增量迭代命令 | 遍历大量 key 时阻塞远小于 KEYS |
| WGS84 | 世界大地测量系统 1984 | 经纬度标准坐标系 |

---

## 二、执行摘要

### 2.1 一句话结论

三个模块覆盖 Redis 三种高级用法的边界条件：**BloomFilter 是用 SETBIT/GETBIT 自实现的**（不依赖 RedisBloom 模块），Geo 是原生 `opsForGeo()` API 的直接使用，SCAN 是 RedisConnection 层的增量迭代封装——**三个模块都用原生 Redis 核心命令**，零外部模块依赖。

### 2.2 关键洞察

1. **BloomFilter 的哈希函数是自己写的 MurmurHash3**（x86_32 版本），hash 个数固定为 7，不是数学公式 `k = (m/n) * ln2` 动态计算
2. **Geo 没有自定义坐标转换**，直接用 `Point(longitude, latitude)` 原生 WGS84
3. **Scan 用的是 `RedisConnection` 而非 `RedisTemplate`**——因为 `RedisTemplate` 的便捷 API 不直接暴露 `match` 和 `count` 参数

---

## 三、候选方案横向对比

### 3.1 对比总表

| 维度 | Redis-Bloom | Redis-Geo | Redis-Scan |
|------|-------------|-----------|------------|
| Redis 核心命令 | SETBIT / GETBIT | GEOADD / GEODIST / GEORADIUS | SCAN / HSCAN / SSCAN / ZSCAN |
| 哈希函数 | 自实现 MurmurHash3 + double hashing | GeoHash（Redis 内部） | 无 |
| 外部依赖 | ❌ 不依赖 RedisBloom 模块 | ❌ | ❌ |
| 数据结构 | String 类型（位图） | ZSet（score = GeoHash） | 多种（遍历原结构） |
| 核心工具类 | `BloomTool` | 无直接工具类（用 RedisTemplate） | `ScanTool` |
| hash / 精度参数 | `BITMAP_SIZE` + `HASH_COUNT=7` | 默认精度 | `count` + `match` |
| Controller 接口 | `/{id}` add/exists/reset | IntegrationTCase 直接调 API | `/{id}` scan + hScan + sScan + zScan |

### 3.2 Redis-Bloom（SpringBoot-Redis-Bloom）

**核心原理**：

```
1. 哈希计算：对元素做 MurmurHash3 → double hashing 生成 7 个 bit 偏移
2. 添加：SETBIT bitmap_key offset 1（原子设置 7 个 bit）
3. 存在判断：GETBIT bitmap_key offset 逐个检查，7 个全为 1 → 可能存在；有 0 → 一定不存在
```

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `BloomTool` | 工具类 | `init()` 设置位图大小 + hash 个数；`add()` 设 bit；`exists()` 查 bit；`murmurHash3()` 自实现 |
| `RedisConfig` | Config | Lettuce 连接池 |

**Maven 依赖**：`spring-boot-starter-data-redis` · `commons-pool2` · `hutool-core` · `gson` · `lombok`

**中间件**：单实例 Redis 6.2.17（**原生 Redis 镜像不含 RedisBloom 模块**，所以用 SETBIT/GETBIT 自实现）

**实验结果**：IntegrationTCase 通过。门禁：Socket → Redis 6380。

### 3.3 Redis-Geo（SpringBoot-Redis-Geo）

**核心原理**：直接用 `RedisTemplate.opsForGeo()` API。

```
opsForGeo().add("geo:key", new Point(longitude, latitude), "memberId")
opsForGeo().distance("geo:key", "A", "B", Metrics.KILOMETERS)
opsForGeo().radius("geo:key", "memberId", distance, unit)
opsForGeo().position("geo:key", "memberId")
```

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `RedisConfig` | Config | Lettuce 连接池 |

**注意**：Geo 模块**没有 Controller**，IntegrationTCase 直接调用 `RedisTemplate.opsForGeo()` API 验证。

### 3.4 Redis-Scan（SpringBoot-Redis-Scan）

**核心原理**：用 `RedisConnection`（不是 RedisTemplate 的便捷 API）调用 SCAN 命令：

```java
RedisConnection conn = ...;
ScanOptions options = ScanOptions.scanOptions().match(pattern).count(count).build();
Cursor<byte[]> cursor = conn.scan(options);
while (cursor.hasNext()) { ... }
cursor.close();
```

**组件清单**：

| 组件 | 类型 | 职责 |
|------|------|------|
| `ScanTool` | 工具类 | `scan()` 遍历 key / `hScan()` 遍历 hash / `sScan()` 遍历 set / `zScan()` 遍历 zset |
| `RedisConfig` | Config | Lettuce 连接池 |

**Maven 依赖**：`spring-boot-starter-data-redis` · `commons-pool2` · `hutool-core` · `gson` · `lombok`

---

## 四、生产边界条件分析

### 4.1 BloomFilter 的边界

| 问题 | 根因 | 修法 |
|------|------|------|
| 误判率非零 | BloomFilter 特性 | 根据容量 n 和期望误判率 p 计算最优位数组大小 m = -n*ln(p)/(ln2)² |
| 无法删除 | 标准 BloomFilter 不支持删除 | 用 Counting BloomFilter（额外存计数） |
| BITMAP_SIZE / HASH_COUNT 硬编码 | 本模块固定值 | 生产场景按实际数据量计算 |
| MurmurHash3 自己实现 vs JDK 默认 | JDK 默认用不同的 hash 函数 | 保持与 SETBIT/GETBIT 实现一致 |

### 4.2 Geo 的边界

| 问题 | 根因 | 修法 |
|------|------|------|
| 坐标存储是 WGS84 | Redis Geo 内部用 GeoHash 编码 | 不影响使用，但不同坐标系（GCJ-02 BD-09）需要转换 |
| GEORADIUS 内存消耗大 | 一次返回结果可能很多 | 加 COUNT 参数限制返回数 |
| Redis 版本依赖 | Geo 是 Redis 3.2+ 才有的 | 生产 Redis ≥ 3.2 |

### 4.3 SCAN 的边界

| 问题 | 根因 | 修法 |
|------|------|------|
| SCAN 不是完全隔离 | 迭代期间 key 被删除/新增可能被跳过或重复 | 业务层自己做幂等 |
| COUNT 只是建议 | Redis 可能返回多或少于 COUNT | 依赖 cursor 完整迭代 |
| RedisTemplate 没有 ScanOption 参数 | 便捷 API 封装了 cursor 管理 | 直接用 `RedisConnection` 层 |
| 不要在 Jedis/Lettuce 间混淆 | Lettuce 是异步/同步双模式 | SpringBoot 2.x 默认 Lettuce，直接用 |

---

## 五、选型矩阵

| 场景 | Redis 用法 | 对应模块 | 备注 |
|------|-----------|----------|------|
| 黑名单判断、存在性概率检查 | BloomFilter | Bloom | 生产建议用 Redisson RBloomFilter |
| 附近的人、地理围栏 | Geo | Geo | — |
| 遍历大量 key 不带阻塞 | SCAN | Scan | 不要用 KEYS |

---

## 六、参考资料

- [Redis 官方: Data Structures](https://redis.io/docs/latest/develop/data-types/) — 位图 / Geo / SCAN 命令
- [Counting Bloom Filter](https://en.wikipedia.org/wiki/Bloom_filter#Counting_filters) — 支持删除的变体

---

## 变更记录

| 日期 | 版本 | 变更 |
|------|------|------|
| 2026-12-06 | v1.0 | 初稿 |
