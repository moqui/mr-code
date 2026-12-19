package android.content;

import android.database.Cursor;
import android.net.Uri;
import android.os.CancellationSignal;
import fake.Device;
import fake.Documents;
import java.io.FileNotFoundException;
import java.util.List;

/** Reads the fake document provider (fake.Documents) as a system file picker grants it. */
public class ContentResolver {
    public Cursor query(Uri uri, String[] columns, String selection, String[] args, String order, CancellationSignal signal) {
        Documents d = Device.now.documents;
        String[] parts = uri.toString().split("/");
        String tree = parts[4];
        if (d.revoked.contains(tree)) throw new SecurityException("Permission Denial");
        List<Documents.Entry> entries = d.trees.get(tree);
        if (entries == null) return null;
        return new Cursor(entries, d.loading.contains(tree));
    }
    public android.content.res.AssetFileDescriptor openAssetFileDescriptor(Uri uri, String mode, CancellationSignal signal) throws FileNotFoundException {
        Documents d = Device.now.documents;
        d.reads.add(uri.toString());
        String s = uri.toString();
        String[] parts = s.split("/");
        if (s.contains("/tree/")) {
            String tree = parts[4], id = parts[parts.length - 1];
            if (d.revoked.contains(tree)) throw new SecurityException("Permission Denial");
            for (Documents.Entry e : d.trees.getOrDefault(tree, List.of())) if (e.id.equals(id)) return new android.content.res.AssetFileDescriptor(e.content);
            throw new FileNotFoundException(s);
        }
        String name = parts[parts.length - 1];
        if (d.revoked.contains(name)) throw new SecurityException("Permission Denial");
        byte[] b = d.files.get(name);
        if (b == null) throw new FileNotFoundException(s);
        return new android.content.res.AssetFileDescriptor(b);
    }
}
