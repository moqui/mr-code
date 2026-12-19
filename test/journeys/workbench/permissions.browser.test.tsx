import type { RuntimeMode } from "@t3tools/contracts";
import { useState } from "react";
import { expect, it } from "vite-plus/test";
import { userEvent } from "vite-plus/test/browser";

import { act, render } from "../../../apps/web/test/render";
import { ComposerContextPermissions } from "../../../apps/web/src/components/ComposerContextPermissions";

function Permissions() {
  const [mode, setMode] = useState<RuntimeMode>("approval-required");
  return (
    <>
      <ComposerContextPermissions
        environmentId={null}
        runtimeMode={mode}
        supportedRuntimeModes={undefined}
        instanceId={undefined}
        cwd={null}
        onRuntimeModeChange={setMode}
      />
      <output>{mode}</output>
    </>
  );
}

const radios = () =>
  [...document.querySelectorAll<HTMLElement>('[role="menuitemradio"]')].map((item) => {
    const describedBy = item.getAttribute("aria-describedby");
    const description = describedBy
      ? describedBy
          .split(" ")
          .map((id) => document.getElementById(id)?.textContent ?? "")
          .join(" ")
      : "";
    return [item.getAttribute("aria-label") ?? item.textContent, description];
  });

it("cmo5m Permissions offers Supervised, Auto-accept edits, Auto and Full access, each with its description", async () => {
  await using screen = await render(<Permissions />, { router: false });
  await userEvent.click(screen.getByRole("button", { name: "Permissions: Supervised" }));
  await act(async () => {});
  expect(radios()).toEqual([
    ["Supervised", "Ask before commands and file changes."],
    ["Auto-accept edits", "Auto-approve edits, ask before other actions."],
    ["Auto", "Supported providers approve routine actions; others still ask."],
    ["Full access", "Allow commands and edits without prompts."],
  ]);
  const full = [...document.querySelectorAll<HTMLElement>('[role="menuitemradio"]')][3]!;
  await userEvent.click(full);
  await act(async () => {});
  expect(screen.getByRole("status").element().textContent).toBe("full-access");
  expect(screen.getByRole("button", { name: "Permissions: Full access" }).element()).toBeVisible();
});
