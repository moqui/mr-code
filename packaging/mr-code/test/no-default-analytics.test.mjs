// Usage events leave the machine only for an ingest the operator names. Run: node --test
import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { readFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { test } from "node:test";
import { fileURLToPath } from "node:url";

const root = join(dirname(fileURLToPath(import.meta.url)), "../../..");
const { resolveIngestTarget } = await import(
  join(root, "apps/server/src/telemetry/ingestTarget.ts")
);

test("telemetry needs enabled, a host and a key", () => {
  const host = "https://collector.example";
  const key = "k1";
  assert.equal(resolveIngestTarget({ enabled: undefined, host: undefined, key: undefined }), null);
  assert.equal(resolveIngestTarget({ enabled: true, host: undefined, key: undefined }), null);
  assert.equal(resolveIngestTarget({ enabled: true, host, key: undefined }), null);
  assert.equal(resolveIngestTarget({ enabled: true, host: undefined, key }), null);
  assert.equal(resolveIngestTarget({ enabled: true, host: " ", key: " " }), null);
  assert.equal(resolveIngestTarget({ enabled: false, host, key }), null);
  assert.equal(resolveIngestTarget({ enabled: undefined, host, key }), null);
  assert.equal(resolveIngestTarget({ enabled: true, host: "not a url", key }), null);
  assert.equal(resolveIngestTarget({ enabled: true, host: "ftp://collector.example", key }), null);
  assert.deepEqual(resolveIngestTarget({ enabled: true, host: `${host}/`, key: ` ${key} ` }), {
    host,
    key,
  });
});

test("the analytics service has no built-in ingest key or host", () => {
  const source = readFileSync(join(root, "apps/server/src/telemetry/AnalyticsService.ts"), "utf8");
  for (const name of ["T3CODE_TELEMETRY_KEY", "T3CODE_TELEMETRY_HOST"]) {
    assert.match(source, new RegExp(`"${name}"\\)\\.pipe\\(Config\\.option\\)`), `${name} has no default`);
  }
  assert.match(source, /resolveIngestTarget\(/);
});

test("server and web sources carry no third-party analytics endpoint or key", () => {
  const files = execFileSync(
    "git",
    ["ls-files", "--", "apps/server/src", "apps/web/src", "apps/desktop/src", "packages/shared/src"],
    { cwd: root, encoding: "utf8" },
  )
    .split("\n")
    .filter((file) => /\.(ts|tsx|js|mjs|cjs)$/.test(file) && !/\.test\./.test(file));
  const found = [];
  for (const file of files) {
    const text = readFileSync(join(root, file), "utf8");
    if (/ingest\.t3\.codes|["'`]phc_[A-Za-z0-9]{20,}/.test(text)) found.push(file);
  }
  assert.deepEqual(found, []);
});
