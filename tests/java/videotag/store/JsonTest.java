package videotag.store;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Json 读写与边界输入的真单元测试。 */
class JsonTest {

    @Test
    void parsesPrimitiveAndCompositeValues() {
        Map<String, Object> m = Json.parseObject("""
                {
                  "name": "视频",
                  "count": 42,
                  "ratio": 1.5,
                  "ok": true,
                  "none": null,
                  "items": [1, "two", false]
                }
                """);
        assertEquals("视频", m.get("name"));
        assertEquals(42L, m.get("count"));
        assertEquals(1.5d, m.get("ratio"));
        assertEquals(Boolean.TRUE, m.get("ok"));
        assertNull(m.get("none"));
        List<?> items = (List<?>) m.get("items");
        assertEquals(3, items.size());
        assertEquals(1L, items.get(0));
        assertEquals("two", items.get(1));
        assertEquals(Boolean.FALSE, items.get(2));
    }

    @Test
    void parsesEmptyContainers() {
        assertTrue(Json.parseObject("{}").isEmpty());
        assertTrue(((List<?>) Json.parse("[]")).isEmpty());
    }

    @Test
    void writeAndParseRoundTripEscapes() {
        String tricky = "引号\"反斜杠\\换行\n制表\t控制\u0001中文";
        Map<String, Object> root = new java.util.LinkedHashMap<>();
        root.put("s", tricky);
        String json = Json.write(root, false);
        Map<String, Object> back = Json.parseObject(json);
        assertEquals(tricky, back.get("s"));
        assertTrue(json.contains("\\\""), "双引号必须转义");
        assertTrue(json.contains("\\\\"), "反斜杠必须转义");
        assertTrue(json.contains("\\n"));
        assertTrue(json.contains("\\u0001"));
    }

    @Test
    void prettyAndCompactModesDifferButParseEqual() {
        Map<String, Object> root = Map.of("list", List.of(1, 2, 3), "name", "x");
        String pretty = Json.write(root, true);
        String compact = Json.write(root, false);
        assertTrue(pretty.contains("\n"));
        assertFalse(compact.contains("\n"));
        assertTrue(pretty.length() > compact.length());
        assertEquals(Json.parseObject(pretty), Json.parseObject(compact));
    }

    @Test
    void rejectsMalformedJson() {
        for (String bad : new String[]{"{", "[1,", "{\"a\":}", "\"unterminated", "tru", "{\"a\":1", "{\"a\" 1}"}) {
            assertThrows(IllegalArgumentException.class, () -> Json.parse(bad), "应拒绝: " + bad);
        }
        assertThrows(IllegalArgumentException.class, () -> Json.parseObject("[1,2]"));
    }

    @Test
    void rejectsExcessiveNestingButAllowsReasonableDepth() {
        String deep = "[".repeat(Json.MAX_DEPTH + 5) + "]".repeat(Json.MAX_DEPTH + 5);
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> Json.parse(deep));
        assertTrue(ex.getMessage().contains("嵌套过深"));

        String ok = "[".repeat(50) + "1" + "]".repeat(50);
        assertNotNull(Json.parse(ok));
    }

    @Test
    void helperAccessorsReturnDefaultsOnMissingOrWrongType() {
        Map<String, Object> m = Json.parseObject("{\"s\":\"x\",\"n\":7,\"b\":true,\"a\":[1],\"o\":{\"k\":1}}");
        assertEquals("x", Json.str(m, "s", "def"));
        assertEquals("def", Json.str(m, "n", "def"));
        assertEquals(7L, Json.num(m, "n", 99));
        assertEquals(99L, Json.num(m, "missing", 99));
        assertTrue(Json.bool(m, "b", false));
        assertFalse(Json.bool(m, "missing", false));
        assertEquals(1, Json.arr(m, "a").size());
        assertTrue(Json.arr(m, "missing").isEmpty());
        assertEquals(1L, Json.obj(m.get("o")).get("k"));
        assertTrue(Json.obj("not a map").isEmpty());
        assertEquals("def", Json.str(null, "x", "def"));
    }
}
