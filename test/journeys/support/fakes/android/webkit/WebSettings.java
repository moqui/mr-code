package android.webkit;
public class WebSettings {
    public static final int MIXED_CONTENT_NEVER_ALLOW = 1;
    public boolean fileAccess = true, contentAccess = true, javaScript, domStorage; public int mixedContent;
    public void setAllowFileAccess(boolean b) { fileAccess = b; }
    public void setAllowContentAccess(boolean b) { contentAccess = b; }
    public void setJavaScriptEnabled(boolean b) { javaScript = b; }
    public void setDomStorageEnabled(boolean b) { domStorage = b; }
    public void setMixedContentMode(int m) { mixedContent = m; }
}
