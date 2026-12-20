package org.moqui.mrcode;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Opt-in local timings. Only fixed codes and counts can enter the buffer. */
public final class StoryAttempts {
    enum Task {
        CHECK("ConnectServer/acchk"), FOLDER("InspectFolder/afprv"),
        PREVIEW("ImportHistory/aiprj"), IMPORT("ImportHistory/aisav"), DRAFT("DraftOffline/adtxt");
        final String id;
        Task(String id) { this.id = "mr-code:" + id; }
    }
    enum Result {
        OK("ok"), CANCEL("cancelled"), TIMEOUT("timeout"), FAILED("failed");
        final String code;
        Result(String code) { this.code = code; }
    }
    enum Reason {
        denied, unreachable, incompatible, server_5xx, timeout, picker_cancelled, picker_missing,
        preview_unavailable, import_stopped, storage, unlock
    }

    private static final ArrayDeque<Map<String,Object>> recent = new ArrayDeque<>();
    private static boolean enabled;
    private static long generation;
    private static final StoryAttempts OFF = new StoryAttempts(null);
    private final Task task;
    private final long version, start;
    private long waiting, waitFrom;
    private int taps;
    private boolean finished;

    private StoryAttempts(Task task) {
        this.task = task;
        version = generation;
        start = waitFrom = task == null ? 0 : now();
    }
    private static long now() { return System.nanoTime() / 1000000L; }
    public static synchronized void enable(boolean on) {
        if (enabled == on) return;
        generation++;
        enabled = on;
        recent.clear();
    }
    public static synchronized boolean enabled() { return enabled; }
    static synchronized StoryAttempts start(Task task) { return enabled ? new StoryAttempts(task) : OFF; }
    synchronized void ready() {
        if (task != null && waitFrom >= 0) { waiting += Math.max(0, now() - waitFrom); waitFrom = -1; }
    }
    synchronized void submit() {
        if (task != null && !finished) { taps++; waitFrom = now(); }
    }
    synchronized void finish(Result outcome, Reason reason) {
        if (task == null || finished) return;
        finished = true;
        synchronized (StoryAttempts.class) {
            if (!enabled || generation != version) return;
            ready();
            long elapsed = Math.max(0, now() - start);
            Map<String,Object> attrs = new LinkedHashMap<>();
            attrs.put("moqui.attempt.task", task.id);
            attrs.put("moqui.attempt.outcome", outcome.code);
            if (reason != null) attrs.put("moqui.attempt.reason", reason.name());
            attrs.put("moqui.attempt.revision", "1");
            attrs.put("moqui.attempt.steps", taps + 1);
            attrs.put("moqui.attempt.backtracks", 0);
            attrs.put("moqui.input.count", taps);
            attrs.put("moqui.input.pointer", taps);
            attrs.put("moqui.input.keys", 0);
            attrs.put("moqui.wait.ms", Math.min(waiting, elapsed));
            attrs.put("moqui.active.ms", Math.max(0, elapsed - waiting));
            Map<String,Object> span = new LinkedHashMap<>();
            span.put("name", "moqui.attempt");
            span.put("spanId", UUID.randomUUID().toString().replace("-", "").substring(0,16));
            span.put("attributes", attrs);
            if (recent.size() >= 100) recent.removeFirst();
            recent.addLast(span);
        }
    }
    public static synchronized String summary() {
        if (recent.isEmpty()) return "No tasks completed yet.";
        StringBuilder text = new StringBuilder();
        java.util.Iterator<Map<String,Object>> entries = recent.descendingIterator();
        for (int n = 0; entries.hasNext() && n < 5; n++) {
            Map<?,?> attrs = (Map<?,?>) entries.next().get("attributes");
            long elapsed = (long) attrs.get("moqui.wait.ms") + (long) attrs.get("moqui.active.ms");
            String id = (String) attrs.get("moqui.attempt.task");
            if (n > 0) text.append('\n');
            text.append(id.substring(id.indexOf(':') + 1, id.indexOf('/')))
                .append(" · ").append(attrs.get("moqui.attempt.outcome")).append(" · ").append(elapsed).append(" ms");
        }
        return text.toString();
    }
    public static synchronized String preview() {
        StringBuilder text = new StringBuilder();
        for (Map<String,Object> span : recent) text.append(span.get("attributes")).append('\n');
        return text.toString();
    }
}
