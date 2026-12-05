package cn.z201.example.spring.redis.bloom;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 纯 Redis 核心命令实现的 Bloom Filter（零模块依赖）
 *
 * 用 SETBIT / GETBIT + 多个 hash 函数实现，不需要 RedisBloom 模块。
 * 可通过 redis:6.2.17 / 6.2.x 等原生 Redis 直接运行。
 *
 * @author z201.coding@gmail.com
 */
@Component
@Slf4j
public class BloomTool {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    // 位图大小（默认 1000 万位 ≈ 1.2MB）
    private static final int BITMAP_SIZE = 10_000_000;
    // Hash 函数数量
    private static final int HASH_COUNT = 7;

    /**
     * 初始化（占位，Bloom Filter 是动态的，add 时自动 SETBIT）
     */
    public Boolean init(String key, String rate, String size) {
        return true;
    }

    /**
     * 添加元素 — 多个 hash → SETBIT（不管之前有没有，add 就是成功）
     */
    public Boolean add(String key, String value) {
        long[] offsets = hash(value);
        for (long offset : offsets) {
            // SETBIT 返回之前的值（0=首次，1=已存在），都不算失败
            redisTemplate.opsForValue().setBit(key, offset, true);
        }
        return true;
    }

    /**
     * 判断是否存在 — 多个 hash → GETBIT（全 1 才返回 true，允许假阳性）
     */
    public Boolean exists(String key, Object value) {
        if (value == null) return false;
        long[] offsets = hash(value.toString());
        for (long offset : offsets) {
            Boolean bit = redisTemplate.opsForValue().getBit(key, offset);
            if (bit == null || !bit) {
                return false;
            }
        }
        return true;
    }

    /**
     * 多个 hash 函数（double hashing: h1 + i*h2）
     * MurmurHash3 + 二次 hash
     */
    private long[] hash(String value) {
        byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
        long[] result = new long[HASH_COUNT];
        long h1 = murmurHash3(bytes, 0x9747b28c);
        long h2 = murmurHash3(bytes, 0xc2b2ae35);
        for (int i = 0; i < HASH_COUNT; i++) {
            result[i] = Math.abs((h1 + i * h2) % BITMAP_SIZE);
        }
        return result;
    }

    /**
     * MurmurHash3 x86_32 — 稳定的非加密 hash
     */
    private long murmurHash3(byte[] key, int seed) {
        int h1 = seed;
        int c1 = 0xcc9e2d51;
        int c2 = 0x1b873593;
        int len = key.length;
        int nblocks = len / 4;

        for (int i = 0; i < nblocks; i++) {
            int k1 = (key[i * 4] & 0xff)
                   | ((key[i * 4 + 1] & 0xff) << 8)
                   | ((key[i * 4 + 2] & 0xff) << 16)
                   | ((key[i * 4 + 3] & 0xff) << 24);
            k1 *= c1;
            k1 = (k1 << 15) | (k1 >>> 17);
            k1 *= c2;
            h1 ^= k1;
            h1 = (h1 << 13) | (h1 >>> 19);
            h1 = h1 * 5 + 0xe6546b64;
        }

        int k1 = 0;
        int tailIndex = nblocks * 4;
        switch (len & 3) {
            case 3: k1 ^= (key[tailIndex + 2] & 0xff) << 16;
            case 2: k1 ^= (key[tailIndex + 1] & 0xff) << 8;
            case 1: k1 ^= (key[tailIndex] & 0xff);
                    k1 *= c1;
                    k1 = (k1 << 15) | (k1 >>> 17);
                    k1 *= c2;
                    h1 ^= k1;
        }

        h1 ^= len;
        h1 ^= (h1 >>> 16);
        h1 *= 0x85ebca6b;
        h1 ^= (h1 >>> 13);
        h1 *= 0xc2b2ae35;
        h1 ^= (h1 >>> 16);

        return h1 & 0xffffffffL;
    }
}
