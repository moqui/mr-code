import {
  DEFAULT_CLIENT_SETTINGS,
  ProviderDriverKind,
  ProviderInstanceId,
} from "@t3tools/contracts";
import { useState } from "react";
import { expect, it } from "vite-plus/test";
import { page, userEvent } from "vite-plus/test/browser";

import { act, render } from "../../../apps/web/test/render";
import { __setClientSettingsForTests, getClientSettings } from "../../../apps/web/src/hooks/useSettings";
import { deriveProviderInstanceEntries } from "../../../apps/web/src/providerInstances";
import { ProviderModelPicker } from "../../../apps/web/src/components/chat/ProviderModelPicker";
import { FIXED_NOW } from "./fixedClock";

const codex = ProviderInstanceId.make("codex");
const claude = ProviderInstanceId.make("claudeAgent");

function provider(instanceId: ProviderInstanceId, driver: string) {
  return {
    instanceId,
    driver: ProviderDriverKind.make(driver),
    enabled: true,
    installed: true,
    version: null,
    status: "ready" as const,
    auth: { status: "authenticated" as const },
    checkedAt: FIXED_NOW.toISOString(),
    models: [],
    slashCommands: [],
    skills: [],
  };
}

function Picker() {
  const [model, setModel] = useState("gpt-journey");
  return (
    <>
      <output aria-label="Selected model">{model}</output>
      <ProviderModelPicker
        environmentId={null}
        activeInstanceId={codex}
        model={model}
        lockedProvider={null}
        instanceEntries={deriveProviderInstanceEntries([
          provider(codex, "codex"),
          provider(claude, "claudeAgent"),
        ])}
        keybindings={[]}
        modelOptionsByInstance={
          new Map([
            [
              codex,
              [
                { slug: "gpt-journey", name: "GPT Journey" },
                { slug: "gpt-mini-journey", name: "GPT Mini Journey" },
              ],
            ],
            [claude, [{ slug: "claude-journey", name: "Claude Journey" }]],
          ])
        }
        triggerAriaLabel="Choose model"
        onInstanceModelChange={(_, selected) => setModel(selected)}
      />
    </>
  );
}

const options = () =>
  [...document.querySelectorAll<HTMLElement>('[role="option"]')].map((option) => option.textContent);

it("cmo1p Choose model lists Favorites first and then each provider with its own models", async () => {
  using stack = new DisposableStack();
  const previous = getClientSettings();
  stack.defer(() => __setClientSettingsForTests(previous));
  __setClientSettingsForTests({
    ...DEFAULT_CLIENT_SETTINGS,
    favorites: [{ provider: claude, model: "claude-journey" }],
  });
  await using screen = await render(<Picker />);
  await userEvent.click(page.getByRole("button", { name: "Choose model" }));
  await act(async () => {});

  const rail = page.getByRole("toolbar", { name: "Providers" }).element();
  const railButtons = [...rail.querySelectorAll("button")].map((button) =>
    button.getAttribute("aria-label"),
  );
  expect(railButtons.slice(0, 3)).toEqual(["Favorites", "Codex", "Claude"]);
  expect(page.getByPlaceholder("Search models...").element()).toBeInTheDocument();
  // A pickable favorite opens the picker on Favorites, which holds only the favorite.
  expect(page.getByRole("button", { name: "Favorites" }).element()).toHaveAttribute(
    "aria-pressed",
    "true",
  );
  expect(options()).toHaveLength(1);
  expect(options()[0]).toContain("Claude Journey");

  await userEvent.click(page.getByRole("button", { name: "Codex", exact: true }));
  await act(async () => {});
  expect(options().map((text) => text?.match(/GPT (Mini )?Journey/)?.[0])).toEqual([
    "GPT Journey",
    "GPT Mini Journey",
  ]);

  await userEvent.click(page.getByRole("option", { name: /GPT Mini Journey/ }));
  await act(async () => {});
  expect(screen.getByRole("status", { name: "Selected model" }).element().textContent).toBe(
    "gpt-mini-journey",
  );
});
