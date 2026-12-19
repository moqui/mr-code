import { EnvironmentId, ThreadId } from "@t3tools/contracts";
import { parsePatchFiles } from "@pierre/diffs/utils/parsePatchFiles";
import { createRef } from "react";
import { expect, it } from "vite-plus/test";

import { act, render } from "../../../apps/web/test/render";
import { useComposerDraftStore } from "../../../apps/web/src/composerDraftStore";
import { buildDiffReviewComment } from "../../../apps/web/src/reviewCommentContext";
import { composerContextRecordsFromDraft } from "../../../apps/web/src/components/composerContextPresentation";
import {
  ComposerPromptEditorTiptap,
  type ComposerPromptEditorHandle,
} from "../../../apps/web/src/components/ComposerPromptEditorTiptap";
import { snapshotComposerSend } from "../../../apps/web/src/components/ChatView.logic";
import { buildMessageContext } from "../../../apps/web/src/lib/composerContextRecords";

const target = {
  environmentId: EnvironmentId.make("environment-review"),
  threadId: ThreadId.make("thread-review"),
};

/** The composer editor showing the thread draft, with chips for the draft's context. */
function DraftEditor() {
  const draft = useComposerDraftStore((store) => store.getComposerDraft(target));
  const prompt = draft?.prompt ?? "";
  return (
    <ComposerPromptEditorTiptap
      editorRef={createRef<ComposerPromptEditorHandle>()}
      value={prompt}
      cursor={prompt.length}
      contextRecords={composerContextRecordsFromDraft({
        terminalContexts: [],
        reviewComments: draft?.reviewComments ?? [],
      })}
      skills={[]}
      disabled={false}
      placeholder=""
      onChange={(value) => useComposerDraftStore.getState().setPrompt(target, value)}
      onPaste={() => {}}
    />
  );
}

it("crc6c a comment on a diff line becomes a chip in the composer and goes out with the next message", async () => {
  using stack = new DisposableStack();
  useComposerDraftStore.setState(useComposerDraftStore.getInitialState(), true);
  stack.defer(() => useComposerDraftStore.setState(useComposerDraftStore.getInitialState(), true));
  const [fileDiff] = parsePatchFiles(
    [
      "diff --git a/src/settings.ts b/src/settings.ts",
      "--- a/src/settings.ts",
      "+++ b/src/settings.ts",
      "@@ -1,2 +1,2 @@",
      "-export const theme = 'light';",
      "+export const theme = 'dark';",
      " export const locale = 'en-US';",
    ].join("\n"),
    { cacheKeyPrefix: "journey-review" },
  )[0]!.files;
  // What the diff's line comment box builds when the user comments on new line 1.
  const comment = buildDiffReviewComment({
    id: "comment-theme",
    sectionId: "turn:2",
    sectionTitle: "Latest turn",
    filePath: "src/settings.ts",
    fileDiff: fileDiff!,
    range: { start: 1, end: 1, side: "additions" },
    text: "Follow the system theme instead",
  })!;
  useComposerDraftStore.getState().setPrompt(target, "Please fix this");
  useComposerDraftStore.getState().addReviewComment(target, comment);

  await using screen = await render(<DraftEditor />);
  await act(async () => {});
  const chips = [...screen.container.querySelectorAll<HTMLElement>("[aria-label]")]
    .map((element) => element.getAttribute("aria-label")!)
    .filter((label) => label.startsWith("Review comment"));
  expect(chips).toHaveLength(1);
  expect(chips[0]).toMatch(/^Review comment, settings\.ts L1\b/);

  // The send takes the draft as it is and turns its comments into the message's context.
  const draft = useComposerDraftStore.getState().getComposerDraft(target)!;
  const sent = snapshotComposerSend({
    prompt: draft.prompt,
    images: [],
    files: [],
    terminalContexts: [],
    sendableTerminalContexts: [],
    previewAnnotations: [],
    reviewComments: draft.reviewComments,
    threadContexts: [],
    environmentContexts: [],
    replyTo: null,
  });
  const context = buildMessageContext({
    terminalContexts: [],
    reviewComments: sent.reviewComments,
    previewAnnotations: [],
  });
  const record = context?.records.find((entry) => entry.kind === "review-comment");
  expect(record).toMatchObject({
    kind: "review-comment",
    filePath: "src/settings.ts",
    text: "Follow the system theme instead",
    diff: expect.stringContaining("+export const theme = 'dark';"),
  });
  expect(sent.messageText.startsWith("Please fix this")).toBe(true);
  expect(sent.messageText).toContain(record!.contextId);
});
