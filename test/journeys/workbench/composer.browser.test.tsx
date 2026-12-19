import { createRef, useState } from "react";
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
import { DEFAULT_COMPOSER_PLACEHOLDER } from "../../../apps/web/src/composerPlaceholder";
import { m } from "../../../apps/web/src/i18n/messages";
import {
  ComposerPromptEditorTiptap,
  type ComposerPromptEditorHandle,
} from "../../../apps/web/src/components/ComposerPromptEditorTiptap";
import { ComposerPrimaryActions } from "../../../apps/web/src/components/chat/ComposerPrimaryActions";

/** The composer's editor and send button, wired as the chat composer wires them. */
function Composer({ onSend }: { onSend: (prompt: string) => void }) {
  const [prompt, setPrompt] = useState({ value: "", cursor: 0 });
  return (
    <form
      onSubmit={(event) => {
        event.preventDefault();
        onSend(prompt.value);
      }}
    >
      <ComposerPromptEditorTiptap
        editorRef={createRef<ComposerPromptEditorHandle>()}
        value={prompt.value}
        cursor={prompt.cursor}
        contextRecords={new Map()}
        skills={[]}
        disabled={false}
        placeholder={m(DEFAULT_COMPOSER_PLACEHOLDER)}
        onChange={(value, cursor) => setPrompt({ value, cursor })}
        onPaste={() => {}}
      />
      <ComposerPrimaryActions
        compact={false}
        canOperateThread
        pendingAction={null}
        isRunning={false}
        canInterrupt={false}
        isSendBusy={false}
        sendDisabledReason={null}
        isEnvironmentUnavailable={false}
        isPreparingWorktree={false}
        hasSendableContent={prompt.value.trim().length > 0}
        onPreviousPendingQuestion={() => {}}
        onInterrupt={() => {}}
      />
    </form>
  );
}

it("ccw1c the empty composer asks 'Ask anything. @ files, $ skills, / commands' and sends what is typed", async () => {
  const onSend = vi.fn();
  await using screen = await render(<Composer onSend={onSend} />);
  const placeholder = "Ask anything. @ files, $ skills, / commands";
  const editor = screen.container.querySelector<HTMLElement>(".tiptap")!;
  expect(editor.getAttribute("aria-placeholder")).toBe(placeholder);
  expect(screen.container.textContent).toContain(placeholder);
  // The desktop send button is named "Submit message"; "Send message" is the phone's collapsed composer.
  const send = screen.getByRole("button", { name: "Submit message" }).element();
  expect(send).toBeDisabled();

  await userEvent.click(editor);
  await userEvent.keyboard("Rename the settings module");
  await act(async () => {});
  expect(screen.container.textContent).not.toContain(placeholder);
  expect(send).toBeEnabled();
  await userEvent.click(send);
  expect(onSend).toHaveBeenCalledExactlyOnceWith("Rename the settings module");
});
