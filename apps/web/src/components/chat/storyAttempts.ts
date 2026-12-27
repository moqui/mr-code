// Keep the correlation key in memory only. A command receipt does not mean a reply arrived.
type Task = {
  finish(outcome: "ok" | "failed" | "cancelled" | "abandoned", reason?: string): void;
};
type Host = {
  moqui?: { rum?: { beginTask?(name: string, reasons: readonly string[]): Task | undefined } };
};
type Run = { readonly userMessageId: string; readonly status: string };

const pending = new Map<string, Task>();

export function beginChatAttempt(messageId: string) {
  const host = globalThis as Host;
  const task = host.moqui?.rum?.beginTask?.("mr-code:ChatWithAgent/axstr", [
    "dispatch",
    "provider",
  ]);
  if (!task) return;
  pending.get(messageId)?.finish("cancelled");
  if (pending.size >= 64) {
    const oldest = pending.keys().next().value;
    if (oldest !== undefined) {
      pending.get(oldest)?.finish("abandoned");
      pending.delete(oldest);
    }
  }
  pending.set(messageId, task);
  return () => {
    if (pending.get(messageId) !== task) return;
    pending.delete(messageId);
    task.finish("failed", "dispatch");
  };
}

export function observeChatAttempts(runs: readonly Run[]) {
  if (pending.size === 0) return;
  for (const run of runs) {
    const task = pending.get(run.userMessageId);
    if (!task) continue;
    switch (run.status) {
      case "completed":
        task.finish("ok");
        break;
      case "failed":
        task.finish("failed", "provider");
        break;
      case "cancelled":
      case "interrupted":
      case "rolled_back":
        task.finish("cancelled");
        break;
      default:
        continue;
    }
    pending.delete(run.userMessageId);
  }
}
