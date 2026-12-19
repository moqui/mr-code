import { EnvironmentId, RuntimeRequestId } from "@t3tools/contracts";
import { expect, it, vi } from "vite-plus/test";
import { page, userEvent } from "vite-plus/test/browser";

import { act, render } from "../../../apps/web/test/render";
import { AppAtomRegistryProvider } from "../../../apps/web/src/rpc/atomRegistry";
import type { PendingApproval } from "../../../apps/web/src/session-logic";
import { makeThreadFixture } from "../../../apps/web/src/test-fixtures";
import { ThreadRowLeadingStatus } from "../../../apps/web/src/components/ThreadStatusIndicators";
import { TimelinePendingApprovalRow } from "../../../apps/web/src/components/chat/TimelinePendingApprovalRow";
import {
  TimelineRowCtx,
  type TimelineRowSharedState,
} from "../../../apps/web/src/components/chat/timelineRowContext";
import { FIXED_NOW } from "./fixedClock";

vi.mock(import("../../../apps/web/src/state/entities"), async (original) => ({
  ...(await original()),
  useProject: () => null,
}));

const environmentId = EnvironmentId.make("environment-journey");

function approvalRow(approval: PendingApproval, onRespondToApproval = vi.fn(async () => {})) {
  // The row reads only these three fields of the timeline's shared state.
  const shared = {
    respondingRequestIds: [],
    canOperateThread: true,
    onRespondToApproval,
  } as unknown as TimelineRowSharedState;
  return (
    <TimelineRowCtx.Provider value={shared}>
      <TimelinePendingApprovalRow approval={approval} />
    </TimelineRowCtx.Provider>
  );
}

it("caa1r a thread waiting for approval shows Pending Approval on its sidebar row and the file change in its approval request", async () => {
  await using row = await render(
    <AppAtomRegistryProvider>
      <ThreadRowLeadingStatus
        thread={makeThreadFixture({
          environmentId,
          title: "Rename the settings module",
          hasPendingApprovals: true,
          runtime: {
            status: "running",
            activeRunId: null,
            providerInstanceId: null,
            providerName: null,
            lastError: null,
            updatedAt: FIXED_NOW.toISOString(),
          } as never,
        })}
      />
    </AppAtomRegistryProvider>,
  );
  // Approval outranks Working while the run waits.
  expect(row.getByRole("img", { name: "Pending Approval" }).element()).toBeInTheDocument();
  expect(row.getByRole("img", { name: "Working" }).query()).toBeNull();

  await using card = await render(
    approvalRow({
      requestId: RuntimeRequestId.make("approval-file-change"),
      requestKind: "file-change",
      createdAt: FIXED_NOW.toISOString(),
      detail: "src/settings/index.ts",
      responseCapability: "live",
    }),
  );
  const group = card.getByRole("group", { name: "File change approval" }).element();
  expect(card.getByLabelText("File change", { exact: true }).element()).toHaveTextContent(
    "src/settings/index.ts",
  );
  expect(group.textContent).toContain("Waiting for approval");
  expect(card.getByRole("button", { name: "Approve", exact: true }).element()).toBeEnabled();
  expect(card.getByRole("button", { name: "Decline", exact: true }).element()).toBeEnabled();
});

it("caa2d Cancel in More approval options sends the cancel decision for that request", async () => {
  const requestId = RuntimeRequestId.make("approval-command");
  const onRespondToApproval = vi.fn(async () => {});
  await using card = await render(
    approvalRow(
      {
        requestId,
        requestKind: "command",
        createdAt: FIXED_NOW.toISOString(),
        detail: "pnpm run build",
        responseCapability: "live",
      },
      onRespondToApproval,
    ),
  );
  await userEvent.click(card.getByRole("button", { name: "More approval options" }));
  await act(async () => {});
  const items = [
    ...document.querySelectorAll<HTMLElement>('[role="menuitem"]'),
  ].map((item) => item.textContent);
  expect(items).toEqual(["Cancel", "Always allow this session"]);
  await userEvent.click(page.getByRole("menuitem", { name: "Cancel", exact: true }));
  await act(async () => {});
  expect(onRespondToApproval).toHaveBeenCalledExactlyOnceWith(requestId, "cancel");
});
