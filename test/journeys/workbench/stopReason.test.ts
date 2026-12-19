import { RUN_STOPPED_BY_USER_REASON, RunId, ThreadId, TurnItemId } from "@t3tools/contracts";
import { buildThreadFeed } from "@t3tools/client-runtime/work-log/thread-feed";
import * as DateTime from "effect/DateTime";
import { expect, it } from "vite-plus/test";

import { FIXED_NOW } from "./fixedClock";

it("ccw5p a turn the user stopped shows Run interrupted with the reason Stopped by user in the work log", () => {
  const threadId = ThreadId.make("thread-stop");
  const at = DateTime.makeUnsafe(FIXED_NOW.toISOString());
  const item = {
    id: TurnItemId.make("interrupt-result"),
    threadId,
    runId: RunId.make("run-stop"),
    nodeId: null,
    providerThreadId: null,
    providerTurnId: null,
    nativeItemRef: null,
    parentItemId: null,
    ordinal: 1,
    status: "interrupted" as const,
    title: null,
    startedAt: at,
    completedAt: at,
    updatedAt: at,
    type: "run_interrupt_result" as const,
    message: RUN_STOPPED_BY_USER_REASON,
  };
  const activities = buildThreadFeed([
    { position: 0, visibility: "local", sourceThreadId: threadId, sourceItemId: item.id, item },
  ] as never).flatMap((entry) => (entry.type === "activity-group" ? entry.activities : []));
  expect(activities).toHaveLength(1);
  expect(activities[0]).toMatchObject({ summary: "Run interrupted", detail: "Stopped by user" });
});
