package android.content;
public interface SharedPreferences {
    interface Editor {
        Editor putString(String k, String v);
        Editor putBoolean(String k, boolean v);
        Editor remove(String k);
        void apply();
        boolean commit();
    }
    String getString(String k, String d);
    boolean getBoolean(String k, boolean d);
    boolean contains(String k);
    Editor edit();
}
