package android.content;
import java.util.*;
public class Intent {
    public static final String ACTION_OPEN_DOCUMENT_TREE = "android.intent.action.OPEN_DOCUMENT_TREE", ACTION_OPEN_DOCUMENT = "android.intent.action.OPEN_DOCUMENT";
    public static final String CATEGORY_OPENABLE = "android.intent.category.OPENABLE";
    public static final int FLAG_GRANT_READ_URI_PERMISSION = 1;
    final String action; android.net.Uri data; String type; int flags; public final Set<String> categories = new HashSet<>();
    public Intent(String action) { this.action = action; }
    public Intent(String action, android.net.Uri data) { this.action = action; this.data = data; }
    public String getAction() { return action; }
    public android.net.Uri getData() { return data; }
    public Intent setData(android.net.Uri d) { data = d; return this; }
    public Intent addCategory(String c) { categories.add(c); return this; }
    public Intent setType(String t) { type = t; return this; }
    public String getType() { return type; }
    public Intent addFlags(int f) { flags |= f; return this; }
    public int getFlags() { return flags; }
    @Override public String toString() { return action + " " + data; }
}
