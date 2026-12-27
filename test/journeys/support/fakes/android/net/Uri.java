package android.net;
import java.net.URI;
/** android.net.Uri over java.net.URI: the parts MainActivity reads. */
public class Uri {
    final String s; final URI u;
    Uri(String s) { this.s = s; URI p; try { p = new URI(s); } catch (Exception e) { p = null; } u = p; }
    public static Uri parse(String s) { return new Uri(s); }
    public String getScheme() { return u == null ? null : u.getScheme(); }
    public String getHost() { return u == null ? null : u.getHost(); }
    public String getUserInfo() { return u == null ? null : u.getUserInfo(); }
    public String getQuery() { return u == null ? null : u.getQuery(); }
    public String getFragment() { return u == null ? null : u.getFragment(); }
    public String getPath() { return u == null ? null : u.getPath(); }
    public String getEncodedAuthority() { return u == null ? null : u.getRawAuthority(); }
    @Override public String toString() { return s; }
    @Override public boolean equals(Object o) { return o instanceof Uri && ((Uri) o).s.equals(s); }
    @Override public int hashCode() { return s.hashCode(); }
}
