import {
  EnvironmentId,
  NodeId,
  RuntimeRequestId,
  ThreadId,
  TurnItemId,
  type OrchestrationV2ThreadProjection,
} from "@t3tools/contracts";
import { AsyncResult } from "effect/reactivity";
import { useRef, type ComponentProps } from "react";
import { expect, it, vi } from "vite-plus/test";
import { userEvent } from "vite-plus/test/browser";

const delivery = vi.hoisted(() => ({
  calls: [] as unknown[],
  release: null as null | (() => void),
}));

vi.mock(import("../../../apps/web/src/components/ChatMarkdown"), async (importOriginal) => ({
  ...(await importOriginal()),
  default: (({ text }: { text: string }) => <p>{text}</p>) as never,
}));
// The socket command that delivers answers: it records the call and holds it until released.
vi.mock(import("../../../apps/web/src/state/use-orchestration-command"), async (importOriginal) => ({
  ...(await importOriginal()),
  useOrchestrationCommand: (() => (value: unknown) => {
    delivery.calls.push(value);
    return new Promise((resolve) => {
      delivery.release = () => resolve(AsyncResult.success(undefined));
    });
  }) as never,
}));
vi.mock(import("../../../apps/web/src/state/session"), async (importOriginal) => ({
  ...(await importOriginal()),
  readEnvironmentScope: () => true,
}));
vi.mock("../../../apps/web/src/hooks/useSettings", async (importOriginal) => ({
  ...(await importOriginal<object>()),
  useEnvironmentIdentificationMode: () => "none",
}));
vi.mock("../../../apps/web/src/components/SidebarStageBackdrop", () => ({
  StageBackdropButtonArt: () => null,
  useSidebarStageBackdropVariant: () => null,
}));

import { act, render } from "../../../apps/web/test/render";
import { makeThreadProjectionFixture } from "../../../apps/web/src/test-fixtures";
import { ComposerPendingUserInputPanel } from "../../../apps/web/src/components/chat/ComposerPendingUserInputPanel";
import { ComposerPrimaryActions } from "../../../apps/web/src/components/chat/ComposerPrimaryActions";
import {
  usePendingThreadRequests,
  usePendingUserInputDraft,
} from "../../../apps/web/src/components/chat/usePendingThreadRequests";
import { useComposerDraftStore } from "../../../apps/web/src/composerDraftStore";

const questions = [
  { id: "scope", header: "Scope", question: "Which modules should move first?", options: ["Billing", "Search"] },
  { id: "rollout", header: "Rollout", question: "How should this ship?", options: ["Incremental", "All at once"] },
].map(({ options, ...question }) => ({
  ...question,
  options: options.map((label) => ({ label, description: `Pick ${label}` })),
  // Multi-select options do not auto-advance, so only the buttons move between questions.
  multiSelect: true,
}));

function projection(threadId: ThreadId, requestId: string): OrchestrationV2ThreadProjection {
  const base = makeThreadProjectionFixture();
  return {
    ...base,
    thread: { ...base.thread, id: threadId },
    runtimeRequests: [
      {
        id: RuntimeRequestId.make(requestId),
        nodeId: NodeId.make(requestId),
        providerTurnId: null,
        nativeRequestRef: null,
        kind: "user_input" as const,
        status: "pending" as const,
        responseCapability: { type: "message" as const },
        createdAt: base.updatedAt,
        resolvedAt: null,
      },
    ],
    turnItems: [
      {
        id: TurnItemId.make(requestId),
        threadId,
        runId: null,
        nodeId: NodeId.make(requestId),
        providerThreadId: null,
        providerTurnId: null,
        nativeItemRef: null,
        parentItemId: null,
        ordinal: 0,
        status: "completed" as const,
        title: null,
        startedAt: base.updatedAt,
        completedAt: base.updatedAt,
        updatedAt: base.updatedAt,
        type: "user_input_request" as const,
        requestId: RuntimeRequestId.make(requestId),
        questions,
      },
    ],
  } satisfies OrchestrationV2ThreadProjection;
}

/** The pending-question part of the composer: the real hooks, question panel and buttons. */
function QuestionComposer(props: {
  environmentId: EnvironmentId;
  projection: OrchestrationV2ThreadProjection;
}) {
  const { environmentId, projection } = props;
  const threadId = projection.thread.id;
  const promptRef = useRef("");
  const composerRef = useRef(null);
  const requests = usePendingThreadRequests({
    environmentId,
    activeThreadId: threadId,
    serverProjection: projection,
    supportsQuestionAttachments: false,
    composerDraftTarget: { environmentId, threadId },
    setComposerDraftPrompt: (target, prompt) =>
      useComposerDraftStore.getState().setPrompt(target, prompt),
    promptRef,
    composerRef,
    setThreadError: () => {},
  });
  const draft = usePendingUserInputDraft({
    environmentId,
    activeThreadId: threadId,
    activePendingUserInput: requests.activePendingUserInput,
    supportsQuestionAttachments: false,
  });
  const progress = draft.activePendingProgress;
  const pendingAction: ComponentProps<typeof ComposerPrimaryActions>["pendingAction"] = progress
    ? {
        questionIndex: progress.questionIndex,
        isLastQuestion: progress.isLastQuestion,
        canAdvance: progress.canAdvance,
        isResponding: requests.activePendingIsResponding,
        isComplete: Boolean(draft.activePendingResolvedAnswers),
      }
    : null;
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        requests.onAdvanceActivePendingUserInput();
      }}
    >
      <ComposerPendingUserInputPanel
        pendingUserInputs={requests.pendingUserInputs}
        cwd={undefined}
        threadRef={{ environmentId, threadId }}
        respondingRequestIds={requests.respondingRequestIds}
        answers={draft.activePendingDraftAnswers}
        questionIndex={draft.activePendingQuestionIndex}
        onToggleOption={requests.onSelectActivePendingUserInputOption}
        onAdvance={requests.onAdvanceActivePendingUserInput}
        onDismiss={requests.onDismissUserInput}
      />
      <ComposerPrimaryActions
        compact={false}
        canOperateThread
        pendingAction={pendingAction}
        isRunning={false}
        canInterrupt={false}
        isSendBusy={false}
        sendDisabledReason={null}
        isEnvironmentUnavailable={false}
        isPreparingWorktree={false}
        hasSendableContent={false}
        onPreviousPendingQuestion={requests.onPreviousActivePendingUserInputQuestion}
        onInterrupt={() => {}}
      />
    </form>
  );
}

function shownQuestion(container: HTMLElement) {
  const text = container.textContent ?? "";
  return questions.find((question) => text.includes(question.question))?.id ?? null;
}

const button = (container: HTMLElement, name: string) =>
  [...container.querySelectorAll("button")].find((element) => element.textContent === name) ??
  null;

it("caa7q Next question and Previous move between the agent's questions and keep the chosen options", async () => {
  const environmentId = EnvironmentId.make("journey-questions");
  await using screen = await render(
    <QuestionComposer
      environmentId={environmentId}
      projection={projection(ThreadId.make("thread-questions"), "question-navigation")}
    />,
  );
  const { container } = screen;
  expect(shownQuestion(container)).toBe("scope");
  expect(container.textContent).toContain("1/2");
  expect(button(container, "Previous")).toBeNull();
  const next = button(container, "Next question")!;

  await userEvent.click(screen.getByRole("button", { name: /Billing/ }));
  expect(screen.getByRole("button", { name: /Billing/ }).element()).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  await userEvent.click(next);
  await act(async () => {});
  expect(shownQuestion(container)).toBe("rollout");
  expect(container.textContent).toContain("2/2");
  expect(button(container, "Next question")).toBeNull();
  expect(button(container, "Submit answers")).not.toBeNull();

  await userEvent.click(button(container, "Previous")!);
  await act(async () => {});
  expect(shownQuestion(container)).toBe("scope");
  expect(screen.getByRole("button", { name: /Billing/ }).element()).toHaveAttribute(
    "aria-pressed",
    "true",
  );
});

it("caa9s Submit answers shows Submitting... and delivers every answer to the agent", async () => {
  delivery.calls = [];
  const environmentId = EnvironmentId.make("journey-answers");
  const threadId = ThreadId.make("thread-answers");
  await using screen = await render(
    <QuestionComposer environmentId={environmentId} projection={projection(threadId, "question-submit")} />,
  );
  const { container } = screen;
  await userEvent.click(screen.getByRole("button", { name: /Search/ }));
  await userEvent.click(button(container, "Next question")!);
  await act(async () => {});
  await userEvent.click(screen.getByRole("button", { name: /Incremental/ }));
  const submit = button(container, "Submit answers")!;
  expect(submit).toBeEnabled();

  await userEvent.click(submit);
  await act(async () => {});
  const busy = button(container, "Submitting...");
  expect(busy).not.toBeNull();
  expect(busy).toBeDisabled();
  expect(button(container, "Previous")).toBeDisabled();
  expect(delivery.calls).toEqual([
    {
      environmentId,
      input: {
        threadId,
        requestId: RuntimeRequestId.make("question-submit"),
        answers: { scope: ["Search"], rollout: ["Incremental"] },
      },
    },
  ]);

  await act(async () => delivery.release?.());
  expect(button(container, "Submitting...")).toBeNull();
  expect(button(container, "Submit answers")).toBeEnabled();
});
