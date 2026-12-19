package android.webkit;

import java.util.ArrayList;
import java.util.List;

/**
 * The Workbench browser. It loads no page: it keeps the address it shows and each load. A step makes the page
 * navigate (a link, a sign-in redirect or a form) with navigate(), which asks the app's WebViewClient first, as
 * Chromium does, and makes a load fail with httpError() or error().
 */
public class WebView extends android.view.View {
    final WebSettings settings = new WebSettings();
    WebViewClient client;
    String url;
    public final List<String> loads = new ArrayList<>();
    private final List<String> history = new ArrayList<>();
    private int historyIndex = -1;
    /** The JavaScript interfaces the app gives the page, by name. */
    public final java.util.Map<String, Object> interfaces = new java.util.HashMap<>();
    public void addJavascriptInterface(Object o, String name) { interfaces.put(name, o); }
    public boolean hasWindowFocus() { return true; }
    public WebView(android.content.Context c) { super(c); }
    public WebSettings getSettings() { return settings; }
    public void setWebViewClient(WebViewClient c) { client = c; }
    public WebViewClient client() { return client; }
    public WebChromeClient chrome;
    public void setWebChromeClient(WebChromeClient c) { chrome = c; }
    private void pushHistory(String u) {
        while (history.size() > historyIndex + 1) history.remove(history.size() - 1);
        history.add(u);
        historyIndex = history.size() - 1;
    }
    public void loadUrl(String u) { url = u; loads.add(u); pushHistory(u); }
    public String getUrl() { return url; }
    public boolean canGoBack() { return historyIndex > 0; }
    public void goBack() {
        if (historyIndex > 0) {
            historyIndex--;
            url = history.get(historyIndex);
        }
    }
    public WebBackForwardList copyBackForwardList() { return new WebBackForwardList(history, historyIndex); }
    /** A navigation of the page. Returns whether it opened. */
    public boolean navigate(String to, boolean mainFrame, boolean gesture) {
        WebResourceRequest r = WebResourceRequest.of(to, mainFrame, gesture);
        if (client != null && client.shouldOverrideUrlLoading(this, r)) return false;
        if (mainFrame) { url = to; loads.add(to); pushHistory(to); }
        return true;
    }
    public void httpError(int status) { client.onReceivedHttpError(this, WebResourceRequest.of(url, true, false), new WebResourceResponse(status)); }
    public void error(String description) { client.onReceivedError(this, WebResourceRequest.of(url, true, false), new WebResourceError(description)); }
}
