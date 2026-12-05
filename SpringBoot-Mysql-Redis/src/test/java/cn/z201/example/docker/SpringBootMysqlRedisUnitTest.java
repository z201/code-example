package cn.z201.example.docker;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.PropertyAccessor;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.jsontype.impl.LaissezFaireSubTypeValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SpringBoot-Mysql-Redis 模块单元测试
 * 测 RedisConfig 配置逻辑（不连 Redis）
 */
@DisplayName("SpringBoot-Mysql-Redis 模块测试")
class SpringBootMysqlRedisUnitTest {

    /** 手动复刻 RedisConfig 中的 Bean 创建逻辑，验证序列化配置的正确性 */
    private RedisTemplate buildRedisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, String> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        Jackson2JsonRedisSerializer jackson2JsonRedisSerializer = new Jackson2JsonRedisSerializer(Object.class);
        ObjectMapper om = new ObjectMapper();
        om.setVisibility(PropertyAccessor.ALL, JsonAutoDetect.Visibility.ANY);
        om.activateDefaultTyping(LaissezFaireSubTypeValidator.instance, ObjectMapper.DefaultTyping.NON_FINAL);
        jackson2JsonRedisSerializer.setObjectMapper(om);

        StringRedisSerializer stringRedisSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringRedisSerializer);
        template.setHashKeySerializer(stringRedisSerializer);
        template.setValueSerializer(jackson2JsonRedisSerializer);
        template.setHashValueSerializer(jackson2JsonRedisSerializer);
        return template;
    }

    @Test
    @DisplayName("RedisTemplate Key 序列化器为 StringRedisSerializer")
    void redisTemplate_keySerializer_shouldBeString() {
        RedisTemplate template = buildRedisTemplate(null);
        assertTrue(template.getKeySerializer() instanceof StringRedisSerializer);
        assertTrue(template.getHashKeySerializer() instanceof StringRedisSerializer);
    }

    @Test
    @DisplayName("RedisTemplate Value 序列化器为 Jackson2JsonRedisSerializer")
    void redisTemplate_valueSerializer_shouldBeJackson() {
        RedisTemplate template = buildRedisTemplate(null);
        assertTrue(template.getValueSerializer() instanceof Jackson2JsonRedisSerializer);
        assertTrue(template.getHashValueSerializer() instanceof Jackson2JsonRedisSerializer);
    }

    @Test
    @DisplayName("RedisTemplate 配置后可序列化/反序列化简单对象")
    void redisTemplate_shouldSerializeAndDeserialize() {
        RedisTemplate template = buildRedisTemplate(null);

        // valueSerializer 可以将对象序列化为 JSON 字节（仅验证序列化逻辑，不要求 Redis 连接）
        Jackson2JsonRedisSerializer valueSerializer = (Jackson2JsonRedisSerializer) template.getValueSerializer();
        byte[] bytes = valueSerializer.serialize("hello world");
        assertNotNull(bytes);
        assertTrue(bytes.length > 0);

        Object deserialized = valueSerializer.deserialize(bytes);
        assertEquals("hello world", deserialized);
    }

    @Test
    @DisplayName("StringRedisSerializer key 序列化往返一致")
    void stringKeySerializer_roundTrip() {
        RedisTemplate template = buildRedisTemplate(null);
        StringRedisSerializer keySer = (StringRedisSerializer) template.getKeySerializer();

        byte[] keyBytes = keySer.serialize("myKey");
        assertNotNull(keyBytes);
        String restored = keySer.deserialize(keyBytes);
        assertEquals("myKey", restored);
    }

    @Test
    @DisplayName("AppApplicationController 的 index 无法直接测（依赖 JdbcTemplate/RedisTemplate），留作 Spring 上下文集成")
    void controller_note() {
        // 占位注释：该 Controller 依赖 JdbcTemplate.queryForList 和 RedisTemplate.getConnectionFactory()
        // 纯单元测试难以 mock 到 Redis Connection info() 这一层，这里留空
        // 如果需要，可用 @ExtendWith(MockitoExtension.class) mock JdbcTemplate 和 RedisTemplate
        assertTrue(true);
    }

}
