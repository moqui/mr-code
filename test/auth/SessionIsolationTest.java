package org.moqui.mrcode;

import android.webkit.CookieManager;
import android.webkit.ValueCallback;
import android.webkit.WebStorage;
import android.webkit.WebView;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Host-JVM test verifying WebView cookie and storage cleanup on disconnect / home(). */
public final class SessionIsolationTest {
    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    static final class RecordingCookieManager extends CookieManager {
        final List<String> ops = new ArrayList<>();
        @Override public void setAcceptCookie(boolean accept) {}
        @Override public boolean acceptCookie() { return false; }
        @Override public void setAcceptThirdPartyCookies(WebView webview, boolean accept) {}
        @Override public boolean acceptThirdPartyCookies(WebView webview) { return false; }
        @Override public void setCookie(String url, String value) {}
        @Override public void setCookie(String url, String value, ValueCallback<Boolean> callback) {}
        @Override public String getCookie(String url) { return null; }
        @Override public void removeSessionCookie() {}
        @Override public void removeSessionCookies(ValueCallback<Boolean> callback) {}
        @Override public void removeAllCookie() {}
        @Override public void removeAllCookies(ValueCallback<Boolean> callback) { ops.add("removeAllCookies"); }
        @Override public boolean hasCookies() { return false; }
        @Override public void removeExpiredCookie() {}
        @Override public void flush() { ops.add("flush"); }
    }

    static final class RecordingWebStorage extends WebStorage {
        boolean deletedAll;
        @Override public void deleteAllData() { deletedAll = true; }
    }

    public static void main(String[] args) throws Exception {
        RecordingCookieManager cookies = new RecordingCookieManager();
        RecordingWebStorage storage = new RecordingWebStorage();
        MainActivity.clearWebSession(cookies, storage);

        check(cookies.ops.size() == 2, "expected removeAllCookies + flush, got " + cookies.ops);
        check("removeAllCookies".equals(cookies.ops.get(0)), "removeAllCookies must run first");
        check("flush".equals(cookies.ops.get(1)), "flush must follow removeAllCookies");
        check(storage.deletedAll, "WebStorage.deleteAllData must run on disconnect");

        // Null-safety check
        MainActivity.clearWebSession(null, null);

        // Verify home() calls clearWebSession with CookieManager and WebStorage
        Path activityPath = Path.of(System.getProperty("client.dir", "packaging/mr-code/client"), "MainActivity.java");
        String src = Files.readString(activityPath);
        int homeIdx = src.indexOf("private void home()");
        check(homeIdx >= 0, "home() method must exist");
        String homeBody = src.substring(homeIdx, src.indexOf("}", homeIdx + 120));
        check(homeBody.contains("clearWebSession("), "home() must call clearWebSession");
        check(homeBody.contains("CookieManager.getInstance()"), "home() must pass CookieManager.getInstance()");
        check(homeBody.contains("WebStorage.getInstance()"), "home() must pass WebStorage.getInstance()");

        System.out.println("PASS SessionIsolationTest (removeAllCookies + flush + deleteAllData on home/disconnect)");
    }
}
