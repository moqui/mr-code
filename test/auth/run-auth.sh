#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")/../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

android_jar="${ANDROID_JAR:-${ANDROID_HOME:-$HOME/Android/Sdk}/platforms/android-35/android.jar}"
[ -f "$android_jar" ] || { echo "No android.jar found" >&2; exit 2; }
json_jar=$(find "${XDG_CACHE_HOME:-$HOME/.cache}" "$HOME/.gradle" -name 'json-*.jar' 2>/dev/null | head -n 1 || true)
cp_jars="$android_jar"
[ -n "$json_jar" ] && cp_jars="$json_jar:$cp_jars"

mkdir -p "$work/fakes/android/webkit" "$work/classes"
cat > "$work/fakes/android/webkit/WebStorage.java" <<'EOF'
package android.webkit;
public class WebStorage {
    public WebStorage() {}
    public static WebStorage getInstance() { return new WebStorage(); }
    public void deleteAllData() {}
}
EOF
cat > "$work/fakes/android/webkit/CookieManager.java" <<'EOF'
package android.webkit;
public abstract class CookieManager {
    public CookieManager() {}
    public static CookieManager getInstance() { return null; }
    public abstract void setAcceptCookie(boolean accept);
    public abstract boolean acceptCookie();
    public abstract void setAcceptThirdPartyCookies(WebView webview, boolean accept);
    public abstract boolean acceptThirdPartyCookies(WebView webview);
    public abstract void setCookie(String url, String value);
    public abstract void setCookie(String url, String value, ValueCallback<Boolean> callback);
    public abstract String getCookie(String url);
    public abstract void removeSessionCookie();
    public abstract void removeSessionCookies(ValueCallback<Boolean> callback);
    public abstract void removeAllCookie();
    public abstract void removeAllCookies(ValueCallback<Boolean> callback);
    public abstract boolean hasCookies();
    public abstract void removeExpiredCookie();
    public abstract void flush();
}
EOF
javac -nowarn -encoding UTF-8 -d "$work/fakes" -cp "$android_jar" \
    "$work/fakes/android/webkit/WebStorage.java" \
    "$work/fakes/android/webkit/CookieManager.java"

javac -nowarn -encoding UTF-8 -d "$work/classes" -cp "$work/fakes:$cp_jars" \
    "$root"/packaging/mr-code/client/*.java \
    "$root"/test/auth/SessionIsolationTest.java

java -Dclient.dir="$root/packaging/mr-code/client" -cp "$work/classes:$work/fakes:$cp_jars" org.moqui.mrcode.SessionIsolationTest
