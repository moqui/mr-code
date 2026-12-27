// The mocks and setup() below are copied from apps/web/src/components/DiffPanel.browser.test.tsx:
// vi.mock only applies in the test file that calls it.
import { RegistryContext } from "@effect/atom-react";
import { scopedThreadKey } from "@t3tools/client-runtime/environment";
import {
  CheckpointRef,
  DEFAULT_CLIENT_SETTINGS,
  EnvironmentId,
  ProjectId,
  RunId,
  ThreadId,
  TurnItemId,
  type AssetResource,
  type ClientSettings,
  type OrchestrationGetTurnDiffResult,
  type ReviewBranchCommitsResult,
  type ReviewDiffPreviewResult,
  type ReviewDiffPreviewSource,
  type ScopedThreadRef,
  type VcsListRefsResult,
  type VcsStatusResult,
} from "@t3tools/contracts";
import * as DateTime from "effect/DateTime";
import { AsyncResult, Atom, AtomRegistry } from "effect/reactivity";
import { expect, it, vi } from "vite-plus/test";
import { page, userEvent } from "vite-plus/test/browser";

import "../../../apps/web/src/index.css";
import { act, render } from "../../../apps/web/test/render";
import { makeThreadFixture } from "../../../apps/web/src/test-fixtures";
import { FIXED_NOW } from "./fixedClock";

type ResultAtom<A> = Atom.Atom<AsyncResult.AsyncResult<A, Error>>;

const state = vi.hoisted(() => ({
  thread: null as ReturnType<typeof makeThreadFixture> | null,
  threadRef: null as ScopedThreadRef | null,
  previews: new Map<string | null, ResultAtom<ReviewDiffPreviewResult>>(),
  patch: null as unknown as ResultAtom<ReviewDiffPreviewSource>,
  diffFilesCollapsed: false,
  project: { workspaceRoot: "/project", repositoryIdentity: null } as {
    workspaceRoot: string;
    repositoryIdentity: { rootPath: string } | null;
    trackedFolders?: ReadonlyArray<unknown>;
  },
  toolCallItem: null as unknown,
  config: null as unknown as Atom.Atom<null>,
  status: null as unknown as ResultAtom<VcsStatusResult>,
  statusByCwd: new Map<string, ResultAtom<VcsStatusResult>>(),
  taskFolder: null as ResultAtom<unknown> | null,
  localRefs: null as unknown as ResultAtom<VcsListRefsResult>,
  remoteRefs: null as unknown as ResultAtom<VcsListRefsResult>,
  commits: null as unknown as ResultAtom<ReviewBranchCommitsResult>,
  checkpoints: [] as unknown[],
  checkpointDiff: null as Partial<OrchestrationGetTurnDiffResult> | null,
  checkpointDiffReads: 0,
  turnItemDetailReads: 0,
  editorOpens: [] as string[],
}));

vi.mock("../../../apps/web/src/state/server", () => ({
  serverEnvironment: { configValueAtom: () => state.config },
}));
vi.mock("../../../apps/web/src/state/review", () => ({
  reviewEnvironment: {
    diffPreview: ({ input }: { input: { baseRef?: string } }) =>
      state.previews.get(input.baseRef ?? null)!,
    branchCommits: () => state.commits,
    diffFilePatch: () => state.patch,
    diffFileContents: {},
  },
}));
vi.mock("../../../apps/web/src/state/vcs", () => ({
  vcsEnvironment: {
    status: ({ input }: { input: { cwd: string } }) =>
      state.statusByCwd.get(input.cwd) ?? state.status,
    listRefs: ({ input }: { input: { refKind: "local" | "remote" } }) =>
      input.refKind === "local" ? state.localRefs : state.remoteRefs,
  },
}));
vi.mock("../../../apps/web/src/state/entities", () => ({
  useQuietThreadShell: () => state.thread,
  useProject: () => state.project,
  useThreadCheckpointSummaries: () => state.checkpoints,
  useQuietThreadVisibleTurnItems: () => [],
  useQuietThreadProjection: () => null,
}));
vi.mock("../../../apps/web/src/state/filesystem", () => ({
  useFilesystemReadAccess: () => ({ canReadFiles: true, isPending: false, error: null }),
  filesystemEnvironment: { taskFolder: () => state.taskFolder },
}));
vi.mock("../../../apps/web/src/hooks/useThreadRouteTarget", () => ({ useThreadRouteRef: () => state.threadRef }));
vi.mock("../../../apps/web/src/hooks/useSettings", () => ({
  useClientSettings: (select: (settings: ClientSettings) => unknown) =>
    select({ ...DEFAULT_CLIENT_SETTINGS, diffFilesCollapsed: state.diffFilesCollapsed }),
  updateClientSettings: async () => {},
}));
vi.mock("../../../apps/web/src/hooks/useTheme", () => ({
  useRenderedAppearance: () => "dark",
  getRenderedAppearance: () => "dark",
  subscribeRenderedAppearance: () => () => {},
}));
vi.mock("../../../apps/web/src/state/queries", () => ({
  useCheckpointDiff: (_input: unknown, options?: { readonly enabled?: boolean }) => {
    if (options?.enabled) state.checkpointDiffReads += 1;
    return { data: state.checkpointDiff, error: null, isPending: false };
  },
  useTurnItemDetail: (target: unknown) => {
    if (target !== null) state.turnItemDetailReads += 1;
    return {
      data: state.toolCallItem ? { item: state.toolCallItem } : null,
      error: null,
      isPending: false,
    };
  },
  useDebouncedValue: <A,>(value: A) => value,
}));
vi.mock("../../../apps/web/src/state/use-atom-command", () => ({ useAtomCommand: () => async () => {} }));
vi.mock("../../../apps/web/src/editorPreferences", () => ({
  useOpenInPreferredEditor: () => async (target: string) => {
    state.editorOpens.push(target);
    return { _tag: "Success" };
  },
}));
vi.mock("../../../apps/web/src/fileContextMenu", () => ({ useFileContextMenuHandler: () => () => {} }));
vi.mock("../../../apps/web/src/browser/useOpenLink", () => ({ useOpenLink: () => async () => {} }));
vi.mock("../../../apps/web/src/components/diffs/DiffCommentAnnotation", () => ({
  DiffCommentAnnotation: ({
    kind,
    text,
    onTextChange,
  }: {
    kind: "draft" | "comment";
    text: string;
    onTextChange?: (text: string) => void;
  }) =>
    kind === "draft" ? (
      <textarea
        aria-label="Draft review comment"
        value={text}
        onChange={(event) => onTextChange?.(event.target.value)}
      />
    ) : null,
}));
vi.mock(import("../../../apps/web/src/assets/assetUrls"), async (original) => ({
  ...(await original()),
  useAssetUrlState: (
    environmentId: EnvironmentId | null,
    resource: AssetResource | null,
    revision?: string | null,
  ) => {
    const valid =
      environmentId === EnvironmentId.make("environment") &&
      resource !== null &&
      (resource._tag === "draft-workspace-file"
        ? resource.cwd === cwd && resource.path.startsWith(`${cwd}/`)
        : (resource._tag === "workspace-file" || resource._tag === "media-file") &&
          state.thread !== null &&
          resource.threadId === state.thread.id &&
          resource.path.startsWith(`${cwd}/`));
    if (!valid) {
      return { _tag: "Failure" as const };
    }
    return {
      _tag: "Success" as const,
      url: `data:image/gif;base64,R0lGODlhAQABAIAAAP///wAAACH5BAEAAAAALAAAAAABAAEAAAICRAEAOw==#${revision ?? ""}`,
      expiresAt: Number.MAX_SAFE_INTEGER,
    };
  },
}));
vi.mock("../../../apps/web/src/components/diffs/DiffFileTree", () => ({ DiffFileTree: () => null }));
vi.mock("../../../apps/web/src/components/DiffFilePathCopyButton", () => ({ DiffFilePathCopyButton: () => null }));

import DiffPanel from "../../../apps/web/src/components/DiffPanel";
import { useComposerDraftStore } from "../../../apps/web/src/composerDraftStore";
import { useDiffPanelSessionStore, useDiffPanelStore } from "../../../apps/web/src/diffPanelStore";
import { selectThreadRightPanelState, useRightPanelStore } from "../../../apps/web/src/rightPanelStore";

const cwd = "/project-worktree";
const errorMessage = "Could not find a common commit between 'origin/orphan' and HEAD.";

function preview(): ReviewDiffPreviewResult {
  return {
    cwd,
    generatedAt: DateTime.makeUnsafe("2026-10-30T00:00:00Z"),
    sources: [
      {
        id: "branch",
        kind: "branch-range",
        title: "Changes",
        baseRef: "main",
        headRef: "dev",
        diff: "",
        diffHash: "empty",
        truncated: false,
        patchesDeferred: true,
        files: [],
      },
    ],
  };
}

function setup(failedBaseRef: string | null) {
  const reset = () => {
    useDiffPanelStore.setState({
      byThreadKey: {},
      branchBaseRefByThreadKey: {},
      gitRepositoryPathByThreadKey: {},
    });
    useDiffPanelSessionStore.setState({
      collapsedFileKeysByScopeKey: {},
      knownFileKeysByScopeKey: {},
    });
    useRightPanelStore.setState({ byThreadKey: {}, threadPanelVisibilityByThreadKey: {} });
    useComposerDraftStore.setState({
      draftsByThreadKey: {},
      draftThreadsByThreadKey: {},
      logicalProjectDraftThreadKeyByLogicalProjectKey: {},
    });
  };
  reset();
  state.diffFilesCollapsed = false;
  state.project = { workspaceRoot: "/project", repositoryIdentity: null };
  state.statusByCwd.clear();
  state.taskFolder = null;
  state.toolCallItem = null;
  state.checkpoints = [];
  state.checkpointDiff = null;
  state.checkpointDiffReads = 0;
  state.turnItemDetailReads = 0;
  state.editorOpens = [];
  const patch = Atom.make<AsyncResult.AsyncResult<ReviewDiffPreviewSource, Error>>(
    AsyncResult.initial(),
  );
  state.patch = patch;
  state.threadRef = {
    environmentId: EnvironmentId.make("environment"),
    threadId: ThreadId.make("thread"),
  };
  state.thread = makeThreadFixture({
    ...state.threadRef,
    id: state.threadRef.threadId,
    projectId: ProjectId.make("project"),
    branch: "dev",
    worktreePath: cwd,
  });
  state.previews.clear();
  state.previews.set(null, Atom.make(AsyncResult.success(preview())));
  state.previews.set("main", Atom.make(AsyncResult.success(preview())));
  state.previews.set(failedBaseRef, Atom.make(AsyncResult.fail(new Error(errorMessage))));
  state.config = Atom.make(null);
  state.status = Atom.make(
    AsyncResult.success({
      isRepo: true,
      hasPrimaryRemote: true,
      isDefaultRef: false,
      refName: "dev",
      hasWorkingTreeChanges: false,
      workingTree: { rootPath: cwd, files: [], insertions: 0, deletions: 0 },
      hasUpstream: true,
      aheadCount: 0,
      behindCount: 0,
      pr: null,
    }),
  );
  const refs = (names: string[], isRemote: boolean): VcsListRefsResult => ({
    isRepo: true,
    hasPrimaryRemote: true,
    nextCursor: null,
    totalCount: names.length,
    refs: names.map((name) => ({
      name,
      isRemote,
      ...(isRemote ? { remoteName: "origin" } : {}),
      current: name === "dev",
      isDefault: name === "main",
      worktreePath: null,
    })),
  });
  state.localRefs = Atom.make(AsyncResult.success(refs(["dev", "main"], false)));
  state.remoteRefs = Atom.make(AsyncResult.success(refs(["origin/orphan"], true)));
  state.commits = Atom.make(AsyncResult.success({ commits: [], truncated: false }));
  useDiffPanelStore.getState().selectBranchBaseRef(state.threadRef, failedBaseRef);
  const registry = AtomRegistry.make();
  return {
    registry,
    patch,
    threadRef: state.threadRef,
    [Symbol.dispose]() {
      registry.dispose();
      reset();
    },
  };
}

const turnDiff = [
  "diff --git a/src/settings.ts b/src/settings.ts",
  "--- a/src/settings.ts",
  "+++ b/src/settings.ts",
  "@@ -1,2 +1,3 @@",
  "-export const theme = 'light';",
  "+export const theme = 'dark';",
  "+export const density = 'compact';",
  " export const locale = 'en-US';",
  "diff --git a/src/index.ts b/src/index.ts",
  "--- a/src/index.ts",
  "+++ b/src/index.ts",
  "@@ -1 +1,2 @@",
  " export * from './settings';",
  "+export * from './theme';",
  "",
].join("\n");

function checkpoint(turn: number, minute: number) {
  return {
    runId: `run-${turn}`,
    checkpointTurnCount: turn,
    checkpointRef: `ref-${turn}`,
    status: "ready",
    files: [],
    assistantMessageId: null,
    completedAt: new Date(FIXED_NOW.getTime() - minute * 60_000).toISOString(),
  };
}

async function renderPanel(context: ReturnType<typeof setup>) {
  const screen = await render(
    <RegistryContext.Provider value={context.registry}>
      <div style={{ height: 600, display: "flex", flexDirection: "column" }}>
        <DiffPanel composerDraftTarget={context.threadRef} workspaceMutationId={null} visible />
      </div>
    </RegistryContext.Provider>,
  );
  await act(async () => {});
  return screen;
}

const scopeTrigger = () =>
  document.querySelector<HTMLElement>('[aria-label^="Diff scope: "]')!;

it("crc1o the diff of the latest turn shows its files with their + and - line counts", async () => {
  using context = setup(null);
  state.checkpoints = [checkpoint(1, 30), checkpoint(2, 5)];
  state.checkpointDiff = { diff: turnDiff };
  useDiffPanelStore.getState().selectTurn(context.threadRef, RunId.make("run-2"));
  await using screen = await renderPanel(context);

  expect(scopeTrigger().getAttribute("aria-label")).toBe("Diff scope: Latest turn");
  // Both files together: 3 added lines and 1 removed line.
  const total = screen.getByRole("group", { name: "3 additions, 1 deletions" }).element();
  expect(total.textContent).toBe("+3-1");
});

it("crc3s the diff scope menu switches between Latest turn, an earlier Turn, Changes, Uncommitted and Commits", async () => {
  using context = setup(null);
  state.checkpoints = [checkpoint(1, 30), checkpoint(2, 5)];
  state.checkpointDiff = { diff: turnDiff };
  state.commits = Atom.make(
    AsyncResult.success({
      commits: [
        {
          sha: "a1b2c3d4e5f60718293a4b5c6d7e8f9012345678",
          subject: "Move settings into their own module",
          authorName: "Journey Author",
          authoredAt: FIXED_NOW.toISOString(),
        },
      ],
      truncated: false,
    } as never),
  );
  const key = scopedThreadKey(context.threadRef);
  const selection = () => useDiffPanelStore.getState().byThreadKey[key];
  useDiffPanelStore.getState().selectTurn(context.threadRef, RunId.make("run-2"));
  await using _screen = await renderPanel(context);

  const openMenu = async () => {
    await userEvent.click(scopeTrigger());
    await act(async () => {});
  };
  const item = (name: string) =>
    [...document.querySelectorAll<HTMLElement>('[role^="menuitem"]')].find(
      (element) => element.textContent?.trim() === name,
    ) ?? null;

  // A submenu opens from the keyboard at once; by pointer it waits for a hover delay.
  const openSubmenu = async (name: string) => {
    await act(() => item(name)!.focus());
    await userEvent.keyboard("{ArrowRight}");
    await act(async () => {});
  };

  await openMenu();
  expect(
    [...document.querySelectorAll<HTMLElement>('[role^="menuitem"]')].map((element) =>
      element.textContent?.trim(),
    ),
  ).toEqual(["Changes", "Uncommitted", "Latest turn", "Turn", "Commits"]);
  expect(item("Latest turn")).toHaveAttribute("aria-checked", "true");

  await openSubmenu("Turn");
  const turnOne = [...document.querySelectorAll<HTMLElement>('[role="menuitemradio"]')].find(
    (element) => element.textContent?.startsWith("Turn 1"),
  )!;
  await userEvent.click(turnOne);
  await act(async () => {});
  expect(selection()).toMatchObject({ kind: "turn", turnId: "run-1" });
  expect(scopeTrigger().getAttribute("aria-label")).toBe("Diff scope: Turn 1");

  await openMenu();
  await userEvent.click(item("Uncommitted")!);
  await act(async () => {});
  expect(selection()).toEqual({ kind: "unstaged" });
  expect(scopeTrigger().getAttribute("aria-label")).toBe("Diff scope: Uncommitted");

  await openMenu();
  await userEvent.click(item("Changes")!);
  await act(async () => {});
  expect(selection()).toMatchObject({ kind: "branch" });
  expect(scopeTrigger().getAttribute("aria-label")).toBe("Diff scope: Changes");

  await openMenu();
  await openSubmenu("Commits");
  const commit = [...document.querySelectorAll<HTMLElement>('[role="menuitemradio"]')].find(
    (element) => element.textContent?.includes("Move settings into their own module"),
  )!;
  await userEvent.click(commit);
  await act(async () => {});
  expect(selection()).toMatchObject({
    kind: "commit",
    sha: "a1b2c3d4e5f60718293a4b5c6d7e8f9012345678",
  });

  await openMenu();
  await userEvent.click(item("Latest turn")!);
  await act(async () => {});
  expect(selection()).toMatchObject({ kind: "turn", turnId: "run-2" });
  expect(scopeTrigger().getAttribute("aria-label")).toBe("Diff scope: Latest turn");
});
