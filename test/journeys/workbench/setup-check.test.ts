import { expect, it } from "vite-plus/test";

it("setup: Node runs at 2026-12-15 12:00 America/Denver with locale en-US", () => {
  expect(Intl.DateTimeFormat().resolvedOptions().timeZone).toBe("America/Denver");
  expect(Intl.DateTimeFormat().resolvedOptions().locale).toBe("en-US");
  expect(new Date().toISOString()).toBe("2026-12-15T19:00:00.000Z");
  expect(new Date().getHours()).toBe(12);
});
