package org.moqui.mrcode;

import org.moqui.mrcode.StoryAttempts.Task;
import org.moqui.mrcode.StoryAttempts.Result;
import org.moqui.mrcode.StoryAttempts.Reason;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.*;
import android.widget.Toast;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.InputStream;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final String HOME = "file:///android_asset/index.html";
    private WebView view;
    private ProjectPreview preview;
    private String server;
    private int attempt;
    private boolean checking;
    private StoryAttempts connection;

    private void cancelCheck() {
        if (connection != null) connection.finish(Result.CANCEL, null);
        connection = null;
        ++attempt;
        checking = false;
    }

    private void connect(Uri uri) {
        org.moqui.mobile.IssueReport.trace("A13");
        cancelCheck();
        connection = StoryAttempts.start(Task.CHECK);
        int current = attempt;
        checking = true;
        new Thread(() -> checkServer(uri, current)).start();
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);

        android.widget.LinearLayout layout = new android.widget.LinearLayout(this);
        layout.setOrientation(android.widget.LinearLayout.VERTICAL);
        layout.setGravity(android.view.Gravity.END);
        int size = Math.round(48 * getResources().getDisplayMetrics().density);
        android.widget.LinearLayout bar = new android.widget.LinearLayout(this);
        android.widget.Button draft = new android.widget.Button(this, null, android.R.attr.borderlessButtonStyle);
        preview = new ProjectPreview(this);
        android.widget.Button open = new android.widget.Button(this, null, android.R.attr.borderlessButtonStyle);
        open.setText("Open project");
        open.setAllCaps(false);
        open.setOnClickListener(v -> {
            cancelCheck();
            preview.choose();
        });
        bar.addView(open, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
        draft.setText("Offline draft");
        draft.setAllCaps(false);
        draft.setOnClickListener(v -> {
            cancelCheck();
            LocalDraft.open(this);
        });
        bar.addView(draft, new android.widget.LinearLayout.LayoutParams(0, -2, 1));
        bar.addView(org.moqui.mobile.IssueReport.menu(this),size,size);
        layout.addView(bar, -1, size);
        setContentView(layout);
        layout.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets;
        });
        // Show the local task editor control before starting the browser engine.
        layout.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
            public boolean onPreDraw() {
                layout.getViewTreeObserver().removeOnPreDrawListener(this);
                layout.post(() -> { if (!isFinishing() && !isDestroyed()) startBrowser(layout); });
                return true;
            }
        });
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, android.content.Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != ProjectPreview.FOLDER && requestCode != ProjectPreview.HISTORY) return;
        if (resultCode == RESULT_OK && data != null) preview.inspect(requestCode, data.getData());
        else { preview.cancel(); org.moqui.mobile.IssueReport.trace("D05"); }
    }

    @Override protected void onDestroy() {
        cancelCheck();
        preview.cancel();
        super.onDestroy();
    }

    private void startBrowser(android.widget.LinearLayout layout) {
        view = new WebView(this);
        layout.addView(view,new android.widget.LinearLayout.LayoutParams(-1,0,1));
        WebSettings settings = view.getSettings();
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        // The Workbench's report button and fixed event codes. It cannot set, send or read report data.
        view.addJavascriptInterface(new Object() {
            @JavascriptInterface public void postMessage(String message) {
                runOnUiThread(() -> {
                    if (view == null || isDestroyed() || isFinishing()) return;
                    switch (ReportBridge.decide(message, view.getUrl(), server, view.hasWindowFocus())) {
                        case OPEN: org.moqui.mobile.IssueReport.show(MainActivity.this); break;
                        case TRACE: org.moqui.mobile.IssueReport.trace(message); break;
                        default: break;
                    }
                });
            }
        }, "moquiIssueReport");
        view.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest request) {
                Uri uri = request.getUrl();
                if (request.isForMainFrame() && request.hasGesture() && server == null && HOME.equals(v.getUrl())
                        && "mrcode-local:draft".equals(uri.toString())) {
                    cancelCheck();
                    LocalDraft.open(MainActivity.this);
                    return true;
                }
                if (!"https".equals(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
                    return true;
                }
                if (server == null && request.isForMainFrame() && HOME.equals(v.getUrl())) {
                    cancelCheck();
                    if ("/qapps/code".equals(uri.getPath())) {
                        connect(uri);
                        return true;
                    }
                    if (!"/".equals(uri.getPath())) return true;
                    server = uri.getEncodedAuthority();
                }
                return !uri.getEncodedAuthority().equals(server);
            }

            @Override public void onReceivedHttpError(WebView v, WebResourceRequest request, WebResourceResponse response) {
                if (request.isForMainFrame() && response.getStatusCode() >= 500 && server != null) {
                    Toast.makeText(MainActivity.this, "Server unavailable. You can draft a task offline.", Toast.LENGTH_LONG).show();
                    home();
                }
            }

            @Override public void onReceivedError(WebView v, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) org.moqui.mobile.IssueReport.trace("E04");
                if (request.isForMainFrame() && !HOME.equals(request.getUrl().toString())) {
                    Toast.makeText(MainActivity.this, error.getDescription(), Toast.LENGTH_LONG).show();
                    home();
                }
            }
        });
        boolean automatic = attempt == 0;
        home();
        if (!automatic) return;
        // Start the capability check in parallel with the bundled entry screen. Keep it cancellable.
        String address = getPreferences(MODE_PRIVATE).getString("verified", "");
        Uri uri = Uri.parse(address);
        if ("https".equals(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null
                && uri.getQuery() == null && uri.getFragment() == null && "/qapps/code".equals(uri.getPath())) {
            connect(uri);
        }
    }

    private void checkServer(Uri uri, int current) {
        int responseCode = 0;
        HttpURLConnection request = null;
        try {
            URL url = new URL("https://" + uri.getEncodedAuthority() + "/.well-known/moqui/agent-code");
            request = (HttpURLConnection) url.openConnection();
            request.setInstanceFollowRedirects(false);
            request.setConnectTimeout(10000);
            request.setReadTimeout(10000);
            int status = responseCode = request.getResponseCode();
            if (status == 401 || status == 403) throw new SecurityException();
            if (status == 404) throw new IllegalArgumentException();
            if (status != 200) throw new java.io.IOException();
            final String identity;
            try (InputStream stream = request.getInputStream()) {
                JSONObject info = new JSONObject(ProjectSummary.read(stream, 65536));
                identity = info.getString("environmentId");
                if (!identity.matches("[A-Za-z0-9_.:-]{1,160}")) throw new IllegalArgumentException();
                if (info.getInt("protocol") != 1 || info.getString("environmentId").isEmpty()
                        || !info.getJSONObject("capabilities").getBoolean("moquiNativeEngine")) {
                    throw new IllegalArgumentException();
                }
            }
            runOnUiThread(() -> {
                if (attempt != current || isDestroyed()) return;
                checking = false;
                connection.finish(Result.OK, null);
                android.content.SharedPreferences prefs = getPreferences(MODE_PRIVATE);
                String previous = prefs.getString("environment", "");
                boolean sameOrigin = uri.toString().equals(prefs.getString("verified", ""));
                Runnable proceed = () -> {
                    if (attempt != current || isDestroyed() || isFinishing()) return;
                    prefs.edit().putString("verified", uri.toString()).putString("environment", identity).apply();
                    server = uri.getEncodedAuthority();
                    view.loadUrl(uri.toString());
                };
                if (sameOrigin && identity.equals(previous)) { proceed.run(); return; }
                new android.app.AlertDialog.Builder(this)
                    .setTitle(sameOrigin && !previous.isEmpty() ? "Environment changed" : "Verify this computer")
                    .setMessage("https://" + uri.getEncodedAuthority() + "\nEnvironment " + identity +
                        "\n\nThe server offers the Workbench. Check the address and environment before signing in. Local files stay on your device.")
                    .setPositiveButton("Connect", (dialog, button) -> proceed.run())
                    .setNeutralButton("Report", (dialog, button) -> org.moqui.mobile.IssueReport.show(this))
                    .setNegativeButton("Cancel", (dialog, button) -> prefs.edit().remove("verified").remove("environment").apply())
                    .show();
            });
        } catch (Exception error) {
            final Reason reason = error instanceof SecurityException ? Reason.denied
                : responseCode >= 500 ? Reason.server_5xx
                : error instanceof java.net.SocketTimeoutException ? Reason.timeout
                : error instanceof java.io.IOException ? Reason.unreachable : Reason.incompatible;
            runOnUiThread(() -> {
                if (attempt != current || isDestroyed()) return;
                checking = false;
                connection.finish(reason == Reason.timeout ? Result.TIMEOUT : Result.FAILED, reason);
                String message = error instanceof SecurityException ? "This server denied access. Check your permissions."
                    : error instanceof java.io.IOException ? "Cannot reach this computer. Check the connection or use Open project."
                    : "This server does not offer a compatible Workbench.";
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            });
        } finally {
            if (request != null) request.disconnect();
        }
    }

    /** Clear WebView cookies and web storage so switching servers or accounts cannot leak sessions. */
    static void clearWebSession(android.webkit.CookieManager cookies, android.webkit.WebStorage storage) {
        if (cookies != null) {
            cookies.removeAllCookies(null);
            cookies.flush();
        }
        if (storage != null) {
            storage.deleteAllData();
        }
    }

    private void home() {
        cancelCheck();
        server = null;
        try {
            clearWebSession(android.webkit.CookieManager.getInstance(), android.webkit.WebStorage.getInstance());
        } catch (RuntimeException ignored) { /* WebView storage unavailable */ }
        view.loadUrl(HOME);
    }

    @Override public void onBackPressed() {
        if (view == null) { finish(); return; }
        if (checking) {
            cancelCheck();
            getPreferences(MODE_PRIVATE).edit().remove("verified").remove("environment").apply();
            Toast.makeText(this, "Automatic connection stopped.", Toast.LENGTH_SHORT).show();
        } else if (HOME.equals(view.getUrl())) finish();
        else home();
    }
}
