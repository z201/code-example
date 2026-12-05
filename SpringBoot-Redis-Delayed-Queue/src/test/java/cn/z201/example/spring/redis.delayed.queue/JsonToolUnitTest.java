package cn.z201.example.spring.redis.delayed.queue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JsonTool 工具类单元测试（纯 Gson 序列化/反序列化，无外部依赖）
 */
@DisplayName("JsonTool JSON 工具类测试")
class JsonToolUnitTest {

    private DemoBean demoBean;

    @BeforeEach
    void setUp() {
        demoBean = new DemoBean();
        demoBean.setName("z201");
        demoBean.setAge(28);
        demoBean.setTags(Arrays.asList("java", "spring"));
    }

    @Test
    @DisplayName("build 返回非空 Gson 实例")
    void build_shouldReturnGsonInstance() {
        assertNotNull(JsonTool.build());
    }

    @Test
    @DisplayName("toString 对象转 JSON 字符串")
    void toString_shouldSerializeObject() {
        String json = JsonTool.toString(demoBean);
        assertNotNull(json);
        assertTrue(json.contains("\"name\":\"z201\""));
        assertTrue(json.contains("\"age\":28"));
    }

    @Test
    @DisplayName("toBean JSON 字符串转对象")
    void toBean_shouldDeserializeJson() {
        String json = JsonTool.toString(demoBean);
        DemoBean result = JsonTool.toBean(json, DemoBean.class);
        assertNotNull(result);
        assertEquals("z201", result.getName());
        assertEquals(28, result.getAge());
    }

    @Test
    @DisplayName("toList 泛型擦除后返回 List<Map>（源码注释说明已知问题）")
    void toList_genericErasure_returnsListMap() {
        // 源码注释："泛型在编译期类型被擦除导致报错"
        // TypeToken<List<T>> 被擦除后 Gson 只能返回 LinkedTreeMap
        String json = "[{\"name\":\"a\",\"age\":1}]";
        List<?> list = JsonTool.toList(json, DemoBean.class);
        assertNotNull(list);
        assertEquals(1, list.size());
        assertTrue(list.get(0) instanceof Map, "泛型擦除后应为 Map");
        assertEquals("a", ((Map<?, ?>) list.get(0)).get("name"));
    }

    @Test
    @DisplayName("JsonToList JSON 数组转 List（逐个解析方式）")
    void JsonToList_shouldParseJsonArray() {
        String json = "[{\"name\":\"x\",\"age\":10},{\"name\":\"y\",\"age\":20}]";
        List<DemoBean> list = JsonTool.JsonToList(json, DemoBean.class);
        assertNotNull(list);
        assertEquals(2, list.size());
        assertEquals("x", list.get(0).getName());
        assertEquals(20, list.get(1).getAge());
    }

    @Test
    @DisplayName("toListMaps JSON 转 List<Map>")
    void toListMaps_shouldDeserializeToListMaps() {
        String json = "[{\"key\":\"v1\"},{\"key\":\"v2\"}]";
        List<Map<String, Object>> list = JsonTool.toListMaps(json);
        assertNotNull(list);
        assertEquals(2, list.size());
        assertEquals("v1", list.get(0).get("key"));
    }

    @Test
    @DisplayName("toMaps JSON 转 Map")
    void toMaps_shouldDeserializeToMap() {
        String json = "{\"id\":100,\"code\":\"ok\"}";
        Map<String, Object> map = JsonTool.toMaps(json);
        assertNotNull(map);
        assertEquals(100.0, map.get("id")); // Gson 数字默认 Double
        assertEquals("ok", map.get("code"));
    }

    @Test
    @DisplayName("beanToJson 对象转 JSON（与 toString 等价）")
    void beanToJson_shouldSerializeSameAsToString() {
        String a = JsonTool.toString(demoBean);
        String b = JsonTool.beanToJson(demoBean);
        assertEquals(a, b);
    }

    @Test
    @DisplayName("null 对象 toString 返回 Gson 字符串 'null'")
    void toString_nullInput_returnsGsonNullString() {
        // Gson.toJson(null) 返回 Java 字符串 "null"，不是 Java null
        String result = JsonTool.toString(null);
        assertNotNull(result, "Gson.toJson(null) 应返回非空字符串");
        assertEquals("null", result);
    }

    /** 辅助测试 Bean */
    public static class DemoBean {
        private String name;
        private int age;
        private List<String> tags;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public int getAge() { return age; }
        public void setAge(int age) { this.age = age; }
        public List<String> getTags() { return tags; }
        public void setTags(List<String> tags) { this.tags = tags; }
    }

}
