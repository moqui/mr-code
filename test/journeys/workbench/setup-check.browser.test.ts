import { expect, it } from "vite-plus/test";

it("setup: the browser runs at 2026-12-15 12:00 America/Denver with locale en-US", () => {
  expect(Intl.DateTimeFormat().resolvedOptions().timeZone).toBe("America/Denver");
  expect(navigator.language).toBe("en-US");
  expect(new Date().toISOString()).toBe("2026-12-15T19:00:00.000Z");
  expect(Date.now()).toBe(Date.UTC(2026, 11, 15, 19));
  expect(new Date().getHours()).toBe(12);
});
