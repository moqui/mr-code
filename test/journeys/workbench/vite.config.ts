/**
 * Workbench story-journey tests.
 *
 * Run every journey test (from the repo root):
 *
 *   cd apps/web && \
 *     ../../node_modules/.bin/vp test run --config ../../test/journeys/workbench/vite.config.ts
 *
 * Run some of them: add file filters (paths relative to apps/web) and/or `-t "<step id>"`.
 *
 * This config reuses apps/web/vite.config.ts (plugins, aliases, optimizeDeps, the browser
 * provider, its commands and its setup file) and only swaps the test projects. It includes only
 * test/journeys/workbench/**\/*.test.{ts,tsx}:
 *   - `journeys-browser` runs *.browser.test.{ts,tsx} in headless Chromium,
 *   - `journeys-unit` runs the other *.test.ts files in Node.
 * Both run with time zone America/Denver and locale en-US, and fixedClock.ts fakes Date at
 * 2026-12-15T19:00:00Z (12:00 in Denver) before every test.
 */
import { fileURLToPath } from "node:url";

import { playwright } from "vite-plus/test/browser-playwright";
import type { TestProjectInlineConfiguration } from "vite-plus/test/config";
import "vite-plus/test/config";
import { defineConfig, type Plugin, type UserConfig } from "vite-plus";

import webConfig from "../../../apps/web/vite.config";

export const TIME_ZONE = "America/Denver";
export const LOCALE = "en-US";

// Node reads these when a worker starts; workers inherit them from this process.
process.env.TZ = TIME_ZONE;
process.env.LANG = "en_US.UTF-8";
process.env.LC_ALL = "en_US.UTF-8";

const webRoot = fileURLToPath(new URL("../../../apps/web/", import.meta.url));
const journeyDir = fileURLToPath(new URL("./", import.meta.url));
const fixedClockSetup = fileURLToPath(new URL("./fixedClock.ts", import.meta.url));
// Globs are relative to the root, which stays apps/web so its tsconfig paths and setup apply.
const journeyGlob = "../../test/journeys/workbench/**";

// pnpm links workspace packages under apps/web/node_modules only, so bare imports from these
// files resolve as if apps/web imported them.
function resolveFromWeb(): Plugin {
  const webImporter = fileURLToPath(new URL("../../../apps/web/src/main.tsx", import.meta.url));
  return {
    name: "journeys:resolve-from-web",
    enforce: "pre",
    async resolveId(source, importer, options) {
      if (!importer?.startsWith(journeyDir) || /^[./~]|^\0|^[a-z]+:/i.test(source)) return null;
      return this.resolve(source, webImporter, { ...options, skipSelf: true });
    },
  };
}

const JOURNEY_DEPS = [
  "@base-ui/react/toolbar",
  "@dnd-kit/utilities",
  "diff",
  "effect/reactivity/Atom",
  "@tiptap/core",
  "@tiptap/extension-blockquote",
  "@tiptap/extension-bold",
  "@tiptap/extension-code-block",
  "@tiptap/extension-code",
  "@tiptap/extension-heading",
  "@tiptap/extension-horizontal-rule",
  "@tiptap/extension-italic",
  "@tiptap/extension-list",
  "@tiptap/extension-paragraph",
  "@tiptap/extension-strike",
  "@tiptap/extension-task-item",
  "@tiptap/extension-task-list",
  "@tiptap/pm/commands",
  "@tiptap/pm/history",
  "@tiptap/pm/model",
  "@tiptap/pm/state",
  "@tiptap/pm/transform",
  "@tiptap/pm/view",
  "@tiptap/react",
  "@tiptap/starter-kit",
];

type Project = TestProjectInlineConfiguration & { test: NonNullable<UserConfig["test"]> };

export default defineConfig(async (env) => {
  const resolved = (await (typeof webConfig === "function" ? webConfig(env) : webConfig)) as UserConfig;
  const projects = (resolved.test?.projects ?? []) as Project[];
  const webBrowser = projects.find((project) => project.test?.name === "browser");
  if (!webBrowser?.test.browser) throw new Error("apps/web/vite.config.ts has no browser project");

  const browserProject = {
    ...webBrowser,
    // Dependencies these tests reach that apps/web's browser project does not pre-bundle;
    // finding one mid-run reloads the page and fails the file.
    optimizeDeps: {
      ...webBrowser.optimizeDeps,
      include: [...(webBrowser.optimizeDeps?.include ?? []), ...JOURNEY_DEPS],
    },
    test: {
      ...webBrowser.test,
      name: "journeys-browser",
      include: [`${journeyGlob}/*.browser.test.{ts,tsx}`],
      exclude: [],
      setupFiles: ["./test/browserSetup.ts", fixedClockSetup],
      browser: {
        ...webBrowser.test.browser,
        provider: playwright({ contextOptions: { timezoneId: TIME_ZONE, locale: LOCALE } }),
      },
    },
  } as Project;

  const unitProject = {
    extends: true,
    test: {
      name: "journeys-unit",
      include: [`${journeyGlob}/*.test.{ts,tsx}`],
      exclude: [`${journeyGlob}/*.browser.test.{ts,tsx}`],
      hookTimeout: 15_000,
      testTimeout: 15_000,
      env: { TZ: TIME_ZONE, LANG: "en_US.UTF-8", LC_ALL: "en_US.UTF-8" },
      setupFiles: [fixedClockSetup],
    },
  } as Project;

  return {
    ...resolved,
    root: webRoot,
    plugins: [resolveFromWeb(), ...(resolved.plugins ?? [])],
    server: { ...resolved.server, fs: { ...resolved.server?.fs, allow: [webRoot, journeyDir, fileURLToPath(new URL("../../../", import.meta.url))] } },
    test: { ...resolved.test, projects: [unitProject, browserProject] },
  };
});
