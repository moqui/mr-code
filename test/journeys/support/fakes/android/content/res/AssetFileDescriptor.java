package android.content.res;
import java.io.*;
public class AssetFileDescriptor implements Closeable {
    final byte[] content;
    public AssetFileDescriptor(byte[] c) { content = c; }
    public long getLength() { return content.length; }
    public InputStream createInputStream() { return new ByteArrayInputStream(content); }
    public void close() {}
}
