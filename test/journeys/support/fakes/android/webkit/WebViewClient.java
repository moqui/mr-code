package android.webkit;
public class WebViewClient {
    public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return false; }
    public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse e) {}
    public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) {}
}
