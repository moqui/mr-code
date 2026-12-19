#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
javac --release 8 -d "$out" client/ProjectSummary.java test/ProjectSummaryTest.java
java -cp "$out" org.moqui.mrcode.ProjectSummaryTest
javac --release 8 -d "$out" client/ReportBridge.java test/ReportBridgeTest.java
java -cp "$out" org.moqui.mrcode.ReportBridgeTest client/MainActivity.java
json="${JSON_JAR:-$(find "$HOME/.gradle/caches/modules-2/files-2.1/org.json/json" -name '*.jar' ! -name '*sources*' ! -name '*javadoc*' | sort | tail -1)}"
test -f "$json" || { echo "Set JSON_JAR to an org.json jar" >&2; exit 1; }
javac --release 8 -classpath "$out:$json" -d "$out" client/ProjectHistory.java test/ProjectHistoryTest.java
java -cp "$out:$json" org.moqui.mrcode.ProjectHistoryTest
javac --release 8 -classpath "${ANDROID_HOME:-$HOME/Android/Sdk}/platforms/android-35/android.jar" -d "$out" client/*.java
node --test client/connect.test.cjs
node --test test/no-default-analytics.test.mjs
