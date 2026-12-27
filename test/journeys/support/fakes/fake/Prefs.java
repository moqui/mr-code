package fake;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** SharedPreferences in the phone storage folder: a value outlives the app process, as on a phone. */
public final class Prefs implements android.content.SharedPreferences {
    final File file; final Properties values = new Properties();
    private Prefs(File f) {
        file = f;
        if (f.exists()) try (Reader in = new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8)) { values.load(in); }
        catch (IOException e) { throw new UncheckedIOException(e); }
    }
    public static Prefs open(String name) {
        File dir = new File(Device.now.storage(), "shared_prefs");
        dir.mkdirs();
        return new Prefs(new File(dir, name + ".properties"));
    }
    public synchronized String getString(String k, String d) { return values.getProperty("s." + k, d); }
    public synchronized boolean getBoolean(String k, boolean d) { String v = values.getProperty("b." + k); return v == null ? d : Boolean.parseBoolean(v); }
    public synchronized boolean contains(String k) { return values.containsKey("s." + k) || values.containsKey("b." + k); }
    public Editor edit() {
        Map<String, String> put = new LinkedHashMap<>(); Set<String> removed = new HashSet<>();
        return new Editor() {
            public Editor putString(String k, String v) { put.put("s." + k, v); return this; }
            public Editor putBoolean(String k, boolean v) { put.put("b." + k, Boolean.toString(v)); return this; }
            public Editor remove(String k) { removed.add(k); return this; }
            public void apply() { commit(); }
            public boolean commit() {
                synchronized (Prefs.this) {
                    for (String k : removed) { values.remove("s." + k); values.remove("b." + k); }
                    values.putAll(put);
                    try (Writer out = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) { values.store(out, null); }
                    catch (IOException e) { throw new UncheckedIOException(e); }
                }
                return true;
            }
        };
    }
}
