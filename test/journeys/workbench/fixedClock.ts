import { afterEach, beforeEach, vi } from "vite-plus/test";

/** 2026-12-15 12:00 in America/Denver. Every journey test runs at this instant. */
export const FIXED_NOW = new Date("2026-12-15T19:00:00.000Z");

type FakeTimerName = NonNullable<NonNullable<Parameters<typeof vi.useFakeTimers>[0]>["toFake"]>[number];

/** Fakes Date (and any extra timers) at FIXED_NOW. Tests call it again to add timers. */
export function fixedClock(extra: ReadonlyArray<FakeTimerName> = []) {
  vi.useFakeTimers({ toFake: ["Date", ...extra], now: FIXED_NOW });
}

beforeEach(() => fixedClock());
afterEach(() => {
  vi.useRealTimers();
});
