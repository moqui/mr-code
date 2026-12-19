package android.database;

import fake.Documents;
import java.util.List;

/** The rows of a folder: document id, display name, MIME type, size. */
public class Cursor implements java.io.Closeable {
    final List<Documents.Entry> rows; final boolean loading; int at = -1;
    public Cursor(List<Documents.Entry> rows, boolean loading) { this.rows = rows; this.loading = loading; }
    public boolean moveToNext() { return ++at < rows.size(); }
    public String getString(int c) { Documents.Entry e = rows.get(at); return c == 0 ? e.id : c == 1 ? e.name : c == 2 ? e.mime : String.valueOf(e.size); }
    public boolean isNull(int c) { return c == 3 && rows.get(at).size == null; }
    public long getLong(int c) { return rows.get(at).size; }
    public android.os.Bundle getExtras() { android.os.Bundle b = new android.os.Bundle(); b.putBoolean(android.provider.DocumentsContract.EXTRA_LOADING, loading); return b; }
    public void close() {}
}
