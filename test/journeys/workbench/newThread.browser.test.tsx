import { EnvironmentId, ProjectId } from "@t3tools/contracts";
import { expect, it, vi } from "vite-plus/test";
import { page, userEvent } from "vite-plus/test/browser";

import type { Project } from "../../../apps/web/src/types";

const entities = vi.hoisted(() => ({ projects: [] as ReadonlyArray<Project> }));
vi.mock(import("../../../apps/web/src/state/entities"), async (original) => ({
  ...(await original()),
  useProjects: () => entities.projects,
  useVisibleThreadShells: () => [],
}));

import { act, render } from "../../../apps/web/test/render";
import { DraftHeroHeadline } from "../../../apps/web/src/components/chat/DraftHeroHeadline";
import { FIXED_NOW } from "./fixedClock";

function project(title: string): Project {
  return {
    id: ProjectId.make(`project-${title}`),
    environmentId: EnvironmentId.make("local"),
    title,
    workspaceRoot: `/work/${title}`,
    repositoryIdentity: null,
    defaultModelSelection: null,
    createdAt: FIXED_NOW.toISOString(),
    updatedAt: FIXED_NOW.toISOString(),
    scripts: [],
  };
}

it("cst1n a new thread with several projects asks Choose a project and offers Search projects...", async () => {
  entities.projects = [project("billing"), project("storefront"), project("warehouse")];
  await using screen = await render(
    <DraftHeroHeadline draftId={null} activeProjectRef={null} activeProjectTitle={null} />,
  );
  const heading = screen.getByRole("heading").element();
  expect(heading.textContent).toBe("Choose a project to start");
  const trigger = heading.querySelector<HTMLElement>("[data-draft-project-trigger]")!;
  expect(trigger.textContent).toBe("Choose a project");

  await userEvent.click(trigger);
  await act(async () => {});
  const search = page.getByPlaceholder("Search projects...").element();
  expect(search).toHaveAccessibleName("Search projects");
  const listed = () =>
    [...document.querySelectorAll<HTMLElement>('[role="option"]')].map((option) =>
      option.textContent?.trim(),
    );
  expect(listed()).toEqual(
    expect.arrayContaining([
      expect.stringContaining("billing"),
      expect.stringContaining("storefront"),
      expect.stringContaining("warehouse"),
    ]),
  );

  await userEvent.fill(search, "store");
  await act(async () => {});
  expect(listed().filter((text) => /billing|storefront|warehouse/.test(text ?? ""))).toEqual([
    expect.stringContaining("storefront"),
  ]);
});
