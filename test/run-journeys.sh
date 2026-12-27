#!/usr/bin/env bash
# Run the story journeys (test/journeys) and the contracts (test/contracts) of MR Code.
# No Gradle build, no emulator, no phone, no server and no network:
# - The released Android client (packaging/mr-code/client/*.java) is compiled unchanged with javac against small fakes
#   of the Android classes it touches (test/journeys/support/fakes) and runs on the host JVM. A fake test computer
#   serves /.well-known/moqui/agent-code and the report service (fake.Network); a fake Keystore provider holds the
#   draft and history keys; the phone storage is a folder that outlives an app process.
# - Each step runs on a fixed date, time zone and locale: 2026-12-15 12:00 in America/Denver, en-US. The test build of
#   the released classes reads the journey clock, a seeded id generator and tracked threads in place of the JDK
#   (test/journeys/support/Clocked.java); no test reads the real clock or waits for time.
# - The entry page (index.html and connect.js) runs in a Node vm with a small DOM (test/journeys/EntryPage.test.cjs).
# - The Workbench journeys (test/journeys/workbench) run in the web app's browser test project: they need the
#   workspace dependencies (pnpm install) and Chromium. --workbench runs them.
#
#   test/run-journeys.sh                 client journeys and contracts
#   test/run-journeys.sh --workbench     also the Workbench journeys
#   test/run-journeys.sh --existing      also the older tests: check-preview.sh's Java tests, connect.test.cjs, the report
#                                        contract (tests/report) and the lock test
#   test/run-journeys.sh --planted       also each planted break of test/journeys/planted-breaks.txt: the named
#                                        steps must fail on a copy of the sources with that change (with --workbench,
#                                        also test/journeys/workbench/planted-breaks.txt)
#   test/run-journeys.sh --step <id>     one scenario step id (repeatable)
#   test/run-journeys.sh --repeat <n>    the journeys and contracts n times in a row (a stability check)
#
# Environment:
#   ANDROID_JAR   android.jar of API 35 (default: $ANDROID_HOME/platforms/android-35/android.jar). The released client
#                 is compiled against it once, so the fakes cannot hide an API the real Android lacks.
#   JOURNEY_JARS  a folder for the pinned org.json and ASM jars (default: a cache folder; missing jars are downloaded
#                 from Maven Central and checked against their SHA-256)
#   PLANTED_FILE  another list of planted breaks, in the format of test/journeys/planted-breaks.txt
# Exit 1 when any test fails.
set -euo pipefail
root=$(cd "$(dirname "$0")/.." && pwd)
node --experimental-strip-types --test "$root/test/telemetry/chat.test.mjs"
existing=0 planted=0 repeat=1 workbench=0
steps=()
while [ $# -gt 0 ]; do
    case "$1" in
        --existing) existing=1 ;;
        --planted) planted=1 ;;
        --workbench) workbench=1 ;;
        --step) steps+=("$2"); shift ;;
        --repeat) repeat=$2; shift ;;
        *) echo "Unknown option $1" >&2; exit 2 ;;
    esac
    shift
done
export TZ=America/Denver LANG=en_US.UTF-8 LC_ALL=en_US.UTF-8
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
android_jar=${ANDROID_JAR:-${ANDROID_HOME:-/nonexistent}/platforms/android-35/android.jar}
[ -f "$android_jar" ] || { echo "No android.jar: set ANDROID_JAR" >&2; exit 2; }

# No journey reads the real clock or waits for time.
if grep -nE 'currentTimeMillis|nanoTime|Thread\.sleep|LocalDate(Time)?\.now|Instant\.now|Date\.now|new Date\(|performance\.now|setTimeout|setInterval|Math\.random|sleep\(' \
    "$root"/test/journeys/*.java "$root"/test/journeys/*.test.cjs "$root"/test/contracts/*.test.* "$root"/test/journeys/support/{Phone,Code}.java; then
    echo "not ok clock: a journey or contract reads the real clock or waits (above)"; exit 1
fi

# Pinned tools: Maven Central path and SHA-256.
jars="${JOURNEY_JARS:-${XDG_CACHE_HOME:-$HOME/.cache}/mr-code-journeys}"
mkdir -p "$jars"
fetch() {
    local file="$jars/${1##*/}"
    if [ ! -f "$file" ]; then
        curl -fsSL "https://repo1.maven.org/maven2/$1" -o "$file.part"
        mv "$file.part" "$file"
    fi
    echo "$2  $file" | sha256sum --check --quiet
    printf '%s' "$file"
}
json=$(fetch org/json/json/20240303/json-20240303.jar 3cf6cd6892e32e2b4c1c39e0f52f5248a2f5b37646fdfbb79a66b46b618414ed)
asm=$(fetch org/ow2/asm/asm/9.7.1/asm-9.7.1.jar 8cadd43ac5eb6d09de05faecca38b917a040bb9139c7edeb4cc81c740b713281)

# The released sources. Paths under $src are those of planted-breaks.txt (repository paths).
src="$work/src"
mkdir -p "$src/packaging/mr-code" "$src/apps/server/src"
cp -r "$root/packaging/mr-code/client" "$src/packaging/mr-code/client"
cp -r "$root/apps/server/src/telemetry" "$src/apps/server/src/telemetry"

support="$root/test/journeys/support"
fakes="$work/fakes"
mkdir -p "$fakes" "$work/clocked" "$work/android"
javac -nowarn -encoding UTF-8 -d "$fakes" $(find "$support/fakes" -name '*.java') "$support/Journey.java"
javac -nowarn -encoding UTF-8 -d "$work/clocked" -cp "$asm" "$support/Clocked.java"

# The released client against the real Android API: the fakes must not hide a missing class or method.
javac --release 8 -nowarn -encoding UTF-8 -d "$work/android" -cp "$json:$android_jar" "$src"/packaging/mr-code/client/*.java 2>&1 \
    | grep -vE '^(Note|warning):|^1 warning' || true
[ -f "$work/android/org/moqui/mrcode/MainActivity.class" ] || { echo "not ok the released client does not compile against android.jar"; exit 1; }

# The released client from the sources in $1, into $2: compiled against the fakes, then pointed at the journey phone.
build() {
    mkdir -p "$2"
    javac -nowarn -encoding UTF-8 -d "$2" -cp "$fakes:$json" "$1"/packaging/mr-code/client/*.java || return 1
    java -cp "$asm:$work/clocked" journeys.Clocked "$2"
}
build "$src" "$work/release" > "$work/build.log" 2>&1 || { cat "$work/build.log"; exit 1; }
grep -v '^Note:' "$work/build.log" || true
journeys="$work/journeys"
mkdir -p "$journeys"
javac -nowarn -encoding UTF-8 -d "$journeys" -cp "$work/release:$fakes:$json" "$root"/test/journeys/*.java "$support/Phone.java" "$support/Code.java"
listings=()
javac -nowarn -encoding UTF-8 -d "$journeys" -cp "$journeys:$work/release:$fakes:$json" "$root/test/telemetry/StoryReplay.java"
listings+=(journeys.StoryReplay)
for f in "$root"/test/journeys/*.java; do listings+=("journeys.$(basename "$f" .java)"); done

run_java() { # <released classes> [step ids, comma-separated]
    local args=()
    for id in ${2//,/ }; do args+=(--step "$id"); done
    java -Duser.language=en -Duser.country=US -Duser.timezone=America/Denver -cp "$journeys:$1:$fakes:$json" journeys.Journey "${listings[@]}" "${args[@]}"
}
node_files=("$root"/test/journeys/*.test.cjs "$root"/test/contracts/*.test.*)
run_node() { # <sources> [step ids]
    CODE_ROOT="$root" CODE_SRC="$1" JOURNEY_STEPS="${2:-}" node --test --test-reporter=tap --test-concurrency=1 "${node_files[@]}"
}
run_workbench() { # [step ids]
    (cd "$root/apps/web" && JOURNEY_STEPS="${1:-}" "$root/node_modules/.bin/vp" test run --config "$root/test/journeys/workbench/vite.config.ts")
}

status=0
ids=$(IFS=,; echo "${steps[*]:-}")
for i in $(seq 1 "$repeat"); do
    [ "$repeat" -gt 1 ] && echo "# run $i of $repeat"
    run_java "$work/release" "$ids" || status=1
    run_node "$src" "$ids" > "$work/node.log" 2>&1 || status=1
    grep -E '^(not )?ok |^# (tests|pass|fail)|^# expected failure' "$work/node.log" || true
    grep -E '^ {0,4}not ok' -A 30 "$work/node.log" | head -200 || true
    if [ "$workbench" = 1 ]; then
        run_workbench "$ids" > "$work/web.log" 2>&1 || { status=1; cat "$work/web.log"; }
        grep -E 'Test Files|Tests ' "$work/web.log" || true
    fi
done

if [ "$planted" = 1 ]; then
    echo "# planted breaks"
    n=0 caught=0
    while IFS='|' read -r pids file change; do
        pids=$(echo "$pids" | tr -d ' ') file=$(echo "$file" | tr -d ' ') change=$(echo "$change" | sed 's/^ *//;s/ *$//')
        case "$pids" in ''|\#*) continue ;; esac
        n=$((n + 1))
        copy="$work/planted$n"
        mkdir -p "$copy"
        cp -r "$src" "$copy/src"
        CHANGE="$change" perl -0pi -e 'eval "\$_ =~ $ENV{CHANGE}" or die "no match\n"' "$copy/src/$file" 2>/dev/null || true
        if cmp -s "$src/$file" "$copy/src/$file"; then
            echo "not ok planted $n: the change does not apply to $file: $change"; status=1; rm -rf "$copy"; continue
        fi
        log="$copy/log"
        case "$file" in
            packaging/mr-code/client/*.java)
                if ! build "$copy/src" "$copy/classes" > "$log" 2>&1; then
                    echo "not ok planted $n: the copy does not compile with $file: $change"; grep -m 5 error "$log" | sed 's/^/    /' || true
                    status=1; rm -rf "$copy"; continue
                fi
                run_java "$copy/classes" "$pids" >> "$log" 2>&1 || true
                run_node "$copy/src" "$pids" >> "$log" 2>&1 || true ;;
            *) run_node "$copy/src" "$pids" > "$log" 2>&1 || true ;;
        esac
        missed=()
        for id in ${pids//,/ }; do grep -qE "^ *not ok ([A-Za-z]+|[0-9]+ -) $id " "$log" || missed+=("$id"); done
        if [ ${#missed[@]} -eq 0 ]; then
            caught=$((caught + 1))
            echo "ok planted $n ($pids): $(grep -cE '^ *not ok ([A-Za-z]+|[0-9]+ -) [a-z0-9]+ ' "$log") step test(s) fail with $file: $change"
        else
            echo "not ok planted $n: still passing: ${missed[*]} with $file: $change"; status=1
        fi
        rm -rf "$copy"
    done < "${PLANTED_FILE:-$root/test/journeys/planted-breaks.txt}"
    echo "# planted breaks: $caught of $n caught"
    if [ "$workbench" = 1 ]; then bash "$root/test/journeys/workbench/planted.sh" || status=1; fi
fi

if [ "$existing" = 1 ]; then
    echo "# existing: packaging/mr-code/test (ProjectSummaryTest, ProjectHistoryTest) and connect.test.cjs"
    ex="$work/existing"
    mkdir -p "$ex"
    (javac --release 8 -nowarn -d "$ex" "$root/packaging/mr-code/client/ProjectSummary.java" "$root/packaging/mr-code/test/ProjectSummaryTest.java" \
        && java -cp "$ex" org.moqui.mrcode.ProjectSummaryTest \
        && javac --release 8 -nowarn -cp "$ex:$json" -d "$ex" "$root/packaging/mr-code/client/ProjectHistory.java" "$root/packaging/mr-code/test/ProjectHistoryTest.java" \
        && java -cp "$ex:$json" org.moqui.mrcode.ProjectHistoryTest \
        && node --test "$root/packaging/mr-code/client/connect.test.cjs" 2>&1 | grep -E '^# (pass|fail)') || status=1
    echo "# existing: the report contract (tests/report)"
    (javac --release 8 -nowarn -cp "$json:$android_jar" -d "$ex" "$root/packaging/mr-code/client/IssueReport.java" "$root/packaging/mr-code/client/StoryAttempts.java" "$root/tests/report/ReportContract.java" 2>/dev/null \
        && java -cp "$json:$android_jar:$ex" org.moqui.mobile.ReportContract && echo "report contract passed") || status=1
    echo "# existing: the lock test"
    node --test "$root/test/lock/lock.test.mjs" 2>&1 | grep -E '^# (pass|fail)' || status=1
fi
exit $status
