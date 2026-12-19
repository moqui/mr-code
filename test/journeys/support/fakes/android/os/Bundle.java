package android.os;
import java.util.HashMap;
import java.util.Map;
public class Bundle {
    final Map<String, Object> m = new HashMap<>();
    public boolean getBoolean(String k) { Object v = m.get(k); return v instanceof Boolean && (Boolean) v; }
    public void putBoolean(String k, boolean v) { m.put(k, v); }
    public String getString(String k) { Object v = m.get(k); return v instanceof String ? (String) v : null; }
    public void putString(String k, String v) { m.put(k, v); }
}
