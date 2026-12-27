package fake;

import java.util.*;

/**
 * The phone's document provider: folders (trees) with entries, and single documents such as a history export.
 * A step can make a folder still loading (a cloud folder), revoke access, or block a read until it is cancelled.
 */
public final class Documents {
    public static final class Entry {
        public final String id, name, mime; public final Long size; public byte[] content;
        public Entry(String id, String name, String mime, Long size, byte[] content) { this.id = id; this.name = name; this.mime = mime; this.size = size; this.content = content; }
    }
    public static final String DIR = "vnd.android.document/directory";
    public final Map<String, List<Entry>> trees = new LinkedHashMap<>();
    public final Map<String, byte[]> files = new LinkedHashMap<>();
    public final Set<String> loading = new HashSet<>(), revoked = new HashSet<>();
    /** Each read of a document (its uri). */
    public final List<String> reads = Collections.synchronizedList(new ArrayList<>());

    public String tree(String name, List<Entry> entries) {
        trees.put(name, entries);
        return "content://com.example.documents/tree/" + name;
    }
    public String file(String name, byte[] content) {
        files.put(name, content);
        return "content://com.example.documents/document/" + name;
    }
}
