#!/usr/bin/env bash
# Proves each Workbench journey test can fail. For every line of planted-breaks.txt it backs up
# the named source file, applies the perl substitution in place, runs the named tests, requires
# every named test to fail, and restores the file (a trap restores it even on error).
# Exit 1 when a change does not apply or a named test still passes.
set -euo pipefail

here="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo="$(cd "$here/../../.." && pwd)"
web="$repo/apps/web"

work="$(mktemp -d)"
target=""
backup=""
restore() {
  if [[ -n "$target" && -n "$backup" && -f "$backup" ]]; then cp "$backup" "$target"; fi
  target=""
  backup=""
}
trap 'restore; rm -rf "$work"' EXIT
trap 'exit 1' INT TERM

trim() { local s="$1"; s="${s#"${s%%[![:space:]]*}"}"; printf '%s' "${s%"${s##*[![:space:]]}"}"; }

status=0
line_no=0
while IFS= read -r line || [[ -n "$line" ]]; do
  line_no=$((line_no + 1))
  [[ -z "$(trim "$line")" || "$(trim "$line")" == \#* ]] && continue
  ids="$(trim "${line%%|*}")"
  rest="${line#*|}"
  path="$(trim "${rest%%|*}")"
  sub="$(trim "${rest#*|}")"
  file="$repo/$path"
  echo "== line $line_no: $ids | $path"
  if [[ ! -f "$file" ]]; then
    echo "   FAIL: $path does not exist"; status=1; continue
  fi
  target="$file"
  backup="$work/backup"
  cp "$file" "$backup"
  perl -0pi -e "$sub" "$file"
  if cmp -s "$file" "$backup"; then
    echo "   FAIL: the substitution changed nothing"; restore; status=1; continue
  fi
  pattern="^($(echo "$ids" | tr -d ' ' | tr ',' '|')) "
  report="$work/report.json"
  rm -f "$report"
  (cd "$web" && ../../node_modules/.bin/vp test run \
    --config ../../test/journeys/workbench/vite.config.ts -t "$pattern" \
    --reporter=json --outputFile="$report" >"$work/log.txt" 2>&1) || true
  restore
  if [[ ! -f "$report" ]]; then
    echo "   FAIL: no test report"; tail -20 "$work/log.txt"; status=1; continue
  fi
  if ! node -e '
    const [report, ids] = [require(process.argv[1]), process.argv[2].split(",").map((s) => s.trim())];
    const results = report.testResults.flatMap((file) => file.assertionResults);
    let ok = true;
    for (const id of ids) {
      const named = results.filter((r) => r.title.startsWith(id + " "));
      if (named.length === 0) { console.log(`   FAIL: no test named ${id}`); ok = false; continue; }
      for (const r of named) {
        console.log(`   ${r.status === "failed" ? "failed (as planted)" : "STILL " + r.status}: ${r.title}`);
        if (r.status !== "failed") ok = false;
      }
    }
    process.exit(ok ? 0 : 1);
  ' "$report" "$ids"; then
    status=1
  fi
done <"$here/planted-breaks.txt"

if [[ -n "$(git -C "$repo" status --porcelain apps packages)" ]]; then
  echo "FAIL: sources are not clean after the planted breaks"; git -C "$repo" status --porcelain apps packages; status=1
fi
exit $status
