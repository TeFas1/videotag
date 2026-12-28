package videotag.store;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 极简 JSON 读写实现，避免引入任何第三方依赖。
 * 解析结果：Map / List / String / Long / Double / Boolean / null
 */
public final class Json {

    private final String src;
    private int pos;
    /** 解析嵌套深度上限，防止恶意深嵌套 JSON 触发 StackOverflowError。 */
    public static final int MAX_DEPTH = 256;
    private int depth;

    private Json(String src) {
        this.src = src;
    }

    public static Object parse(String text) {
        Json p = new Json(text);
        p.skipWs();
        Object v = p.readValue();
        return v;
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseObject(String text) {
        Object o = parse(text);
        if (o instanceof Map) return (Map<String, Object>) o;
        throw new IllegalArgumentException("JSON 根节点不是对象");
    }

    private IllegalArgumentException err(String msg) {
        return new IllegalArgumentException("JSON 解析失败(位置 " + pos + "): " + msg);
    }

    private void skipWs() {
        while (pos < src.length() && Character.isWhitespace(src.charAt(pos))) pos++;
    }

    private Object readValue() {
        skipWs();
        if (pos >= src.length()) throw err("内容意外结束");
        char c = src.charAt(pos);
        switch (c) {
            case '{':
            case '[':
                if (depth >= MAX_DEPTH) throw err("嵌套过深（上限 " + MAX_DEPTH + " 层）");
                depth++;
                try {
                    return c == '{' ? readObject() : readArray();
                } finally {
                    depth--;
                }
            case '"':
                return readString();
            case 't':
                expect("true");
                return Boolean.TRUE;
            case 'f':
                expect("false");
                return Boolean.FALSE;
            case 'n':
                expect("null");
                return null;
            default:
                return readNumber();
        }
    }

    private Map<String, Object> readObject() {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++; // {
        skipWs();
        if (pos < src.length() && src.charAt(pos) == '}') {
            pos++;
            return map;
        }
        while (true) {
            skipWs();
            String key = readString();
            skipWs();
            if (pos >= src.length() || src.charAt(pos) != ':') throw err("缺少 ':'");
            pos++;
            map.put(key, readValue());
            skipWs();
            if (pos >= src.length()) throw err("对象未闭合");
            char c = src.charAt(pos);
            if (c == ',') {
                pos++;
                continue;
            }
            if (c == '}') {
                pos++;
                return map;
            }
            throw err("对象中出现非法字符 '" + c + "'");
        }
    }

    private List<Object> readArray() {
        List<Object> list = new ArrayList<>();
        pos++; // [
        skipWs();
        if (pos < src.length() && src.charAt(pos) == ']') {
            pos++;
            return list;
        }
        while (true) {
            list.add(readValue());
            skipWs();
            if (pos >= src.length()) throw err("数组未闭合");
            char c = src.charAt(pos);
            if (c == ',') {
                pos++;
                continue;
            }
            if (c == ']') {
                pos++;
                return list;
            }
            throw err("数组中出现非法字符 '" + c + "'");
        }
    }

    private String readString() {
        if (pos >= src.length() || src.charAt(pos) != '"') throw err("缺少字符串");
        pos++;
        StringBuilder sb = new StringBuilder();
        while (true) {
            if (pos >= src.length()) throw err("字符串未闭合");
            char c = src.charAt(pos++);
            if (c == '"') return sb.toString();
            if (c == '\\') {
                if (pos >= src.length()) throw err("转义未完成");
                char e = src.charAt(pos++);
                switch (e) {
                    case '"': sb.append('"'); break;
                    case '\\': sb.append('\\'); break;
                    case '/': sb.append('/'); break;
                    case 'b': sb.append('\b'); break;
                    case 'f': sb.append('\f'); break;
                    case 'n': sb.append('\n'); break;
                    case 'r': sb.append('\r'); break;
                    case 't': sb.append('\t'); break;
                    case 'u':
                        if (pos + 4 > src.length()) throw err("\\u 转义不完整");
                        sb.append((char) Integer.parseInt(src.substring(pos, pos + 4), 16));
                        pos += 4;
                        break;
                    default:
                        throw err("未知转义 \\" + e);
                }
            } else {
                sb.append(c);
            }
        }
    }

    private Object readNumber() {
        int start = pos;
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if ((c >= '0' && c <= '9') || c == '-' || c == '+' || c == '.' || c == 'e' || c == 'E') pos++;
            else break;
        }
        if (start == pos) throw err("无法识别的值");
        String t = src.substring(start, pos);
        if (t.indexOf('.') < 0 && t.indexOf('e') < 0 && t.indexOf('E') < 0) {
            try {
                return Long.valueOf(t);
            } catch (NumberFormatException ignored) {
                return Double.valueOf(t);
            }
        }
        return Double.valueOf(t);
    }

    private void expect(String word) {
        if (pos + word.length() > src.length() || !src.startsWith(word, pos)) throw err("期望 " + word);
        pos += word.length();
    }

    // ---------------------------------------------------------------- write

    public static String write(Object value) {
        return write(value, true);
    }

    /**
     * @param pretty true = 两空格缩进（便于人工查看/排错）；false = 紧凑输出（记录很多时控制文件体积）
     */
    public static String write(Object value, boolean pretty) {
        StringBuilder sb = new StringBuilder(pretty ? 4096 : 8192);
        writeValue(sb, value, 0, pretty);
        return sb.toString();
    }

    private static void writeValue(StringBuilder sb, Object v, int depth, boolean pretty) {
        if (v == null) {
            sb.append("null");
        } else if (v instanceof String) {
            writeString(sb, (String) v);
        } else if (v instanceof Boolean) {
            sb.append(v.toString());
        } else if (v instanceof Number) {
            Number n = (Number) v;
            if (n instanceof Double || n instanceof Float) {
                double d = n.doubleValue();
                if (d == Math.rint(d) && !Double.isInfinite(d)) sb.append((long) d);
                else sb.append(d);
            } else {
                sb.append(n.longValue());
            }
        } else if (v instanceof Map) {
            writeObject(sb, (Map<?, ?>) v, depth, pretty);
        } else if (v instanceof List) {
            writeArray(sb, (List<?>) v, depth, pretty);
        } else {
            writeString(sb, String.valueOf(v));
        }
    }

    private static void writeObject(StringBuilder sb, Map<?, ?> map, int depth, boolean pretty) {
        if (map.isEmpty()) {
            sb.append("{}");
            return;
        }
        sb.append('{');
        int i = 0;
        for (Map.Entry<?, ?> e : map.entrySet()) {
            if (pretty) {
                sb.append('\n');
                indent(sb, depth + 1);
            }
            writeString(sb, String.valueOf(e.getKey()));
            sb.append(pretty ? ": " : ":");
            writeValue(sb, e.getValue(), depth + 1, pretty);
            if (++i < map.size()) sb.append(',');
        }
        if (pretty) {
            sb.append('\n');
            indent(sb, depth);
        }
        sb.append('}');
    }

    private static void writeArray(StringBuilder sb, List<?> list, int depth, boolean pretty) {
        if (list.isEmpty()) {
            sb.append("[]");
            return;
        }
        sb.append('[');
        for (int i = 0; i < list.size(); i++) {
            if (pretty) {
                sb.append('\n');
                indent(sb, depth + 1);
            }
            writeValue(sb, list.get(i), depth + 1, pretty);
            if (i < list.size() - 1) sb.append(',');
        }
        if (pretty) {
            sb.append('\n');
            indent(sb, depth);
        }
        sb.append(']');
    }

    private static void indent(StringBuilder sb, int depth) {
        for (int i = 0; i < depth; i++) sb.append("  ");
    }

    private static void writeString(StringBuilder sb, String s) {
        sb.append('"');
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"': sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        sb.append('"');
    }

    // ---------------------------------------------------------------- helper

    public static String str(Map<String, Object> m, String key, String def) {
        Object o = m == null ? null : m.get(key);
        return o instanceof String ? (String) o : def;
    }

    public static long num(Map<String, Object> m, String key, long def) {
        Object o = m == null ? null : m.get(key);
        return o instanceof Number ? ((Number) o).longValue() : def;
    }

    public static boolean bool(Map<String, Object> m, String key, boolean def) {
        Object o = m == null ? null : m.get(key);
        return o instanceof Boolean ? (Boolean) o : def;
    }

    @SuppressWarnings("unchecked")
    public static List<Object> arr(Map<String, Object> m, String key) {
        Object o = m == null ? null : m.get(key);
        if (o instanceof List) return (List<Object>) o;
        return new ArrayList<>();
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> obj(Object o) {
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
    }
}
