import { expect, it, vi } from "vite-plus/test";
import { userEvent } from "vite-plus/test/browser";

vi.mock("../../../apps/web/src/hooks/useSettings", async (importOriginal) => ({
  ...(await importOriginal<object>()),
  useEnvironmentIdentificationMode: () => "none",
}));
vi.mock("../../../apps/web/src/components/SidebarStageBackdrop", () => ({
  StageBackdropButtonArt: () => null,
  useSidebarStageBackdropVariant: () => null,
}));

import { act, render } from "../../../apps/web/test/render";
import { BranchToolbarEnvModeSelector } from "../../../apps/web/src/components/BranchToolbarEnvModeSelector";
import { ComposerPrimaryActions } from "../../../apps/web/src/components/chat/ComposerPrimaryActions";

it("cst3m a new thread picks Current checkout or New worktree, and its send waits on Preparing worktree", async () => {
  const onEnvModeChange = vi.fn();
  await using toolbar = await render(
    <BranchToolbarEnvModeSelector
      envLocked={false}
      effectiveEnvMode="local"
      activeWorktreePath={null}
      onEnvModeChange={onEnvModeChange}
    />,
  );
  const workspace = toolbar.getByRole("combobox", { name: "Workspace" }).element();
  expect(workspace.textContent).toContain("Current checkout");
  await userEvent.click(workspace);
  await act(async () => {});
  const options = [...document.querySelectorAll<HTMLElement>('[role="option"]')];
  expect(options.map((option) => option.textContent?.trim())).toEqual([
    "Current checkout",
    "New worktree",
  ]);
  await userEvent.click(options[1]!);
  await act(async () => {});
  expect(onEnvModeChange).toHaveBeenCalledExactlyOnceWith("worktree");

  // While the server makes the worktree, the send button says so and takes no second send.
  const onSubmitMessage = vi.fn();
  await using actions = await render(
    <ComposerPrimaryActions
      compact={false}
      canOperateThread
      pendingAction={null}
      isRunning={false}
      canInterrupt={false}
      isSendBusy
      sendDisabledReason={null}
      isEnvironmentUnavailable={false}
      isPreparingWorktree
      hasSendableContent
      onPreviousPendingQuestion={() => {}}
      onInterrupt={() => {}}
      onSubmitMessage={onSubmitMessage}
    />,
  );
  const send = actions.getByRole("button", { name: "Preparing worktree" }).element();
  expect(send).toBeDisabled();
  expect(send).toHaveAttribute("aria-busy", "true");
});
