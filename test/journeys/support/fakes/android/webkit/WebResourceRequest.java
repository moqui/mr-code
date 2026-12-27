package android.webkit;
public interface WebResourceRequest {
    android.net.Uri getUrl();
    boolean isForMainFrame();
    boolean hasGesture();
    static WebResourceRequest of(String url, boolean main, boolean gesture) {
        android.net.Uri u = android.net.Uri.parse(url);
        return new WebResourceRequest() {
            public android.net.Uri getUrl() { return u; }
            public boolean isForMainFrame() { return main; }
            public boolean hasGesture() { return gesture; }
        };
    }
}
