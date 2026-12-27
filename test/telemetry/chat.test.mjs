import * as NodeAssert from "node:assert/strict";
import * as NodeTest from "node:test";
import {
  beginChatAttempt,
  observeChatAttempts,
} from "../../apps/web/src/components/chat/storyAttempts.ts";

NodeTest.test("only the matching terminal run completes a send", (t) => {
  NodeAssert.equal(beginChatAttempt("off"), undefined);
  const events = [];
  globalThis.moqui = {
    rum: {
      beginTask(name) {
        return { finish: (outcome, reason) => events.push({ name, outcome, reason }) };
      },
    },
  };
  t.after(() => {
    delete globalThis.moqui;
  });
  const reject = beginChatAttempt("private-key");
  beginChatAttempt("other-key");
  const run = (userMessageId, status) => ({ userMessageId, status });
  observeChatAttempts([run("private-key", "queued"), run("previous", "completed")]);
  NodeAssert.equal(events.length, 0);
  observeChatAttempts([run("other-key", "interrupted"), run("private-key", "completed")]);
  reject();
  observeChatAttempts([run("private-key", "completed")]);
  beginChatAttempt("third")();
  beginChatAttempt("last");
  observeChatAttempts([run("last", "failed")]);
  NodeAssert.deepEqual(
    events.map((row) => row.outcome),
    ["cancelled", "ok", "failed", "failed"],
  );
  NodeAssert.deepEqual(
    events.slice(2).map((row) => row.reason),
    ["dispatch", "provider"],
  );
  NodeAssert.doesNotMatch(JSON.stringify(events), /private-key|other-key/);
});
