package fake;

import java.io.File;
import java.util.*;
import java.util.concurrent.*;

/**
 * The fake phone of one app process: its main thread queue, its background work, its toasts, dialogs, menus and
 * started pickers. The phone storage (files, preferences, keys) is a folder that outlives the process.
 * No sleeps and no timed waits: settle() ends on an event, when the main queue is empty and every background task has
 * ended or waits on a held server answer (Computer.hold).
 */
public final class Device {
    public static final Device now = new Device();
    public final Thread main = Thread.currentThread();
    final ArrayDeque<Runnable> queue = new ArrayDeque<>();
    final List<Runnable> delayed = new ArrayList<>();
    int busy, held;
    public final List<String> toasts = new ArrayList<>();
    /** Open dialogs, the last one on top. */
    public final List<android.app.AlertDialog> dialogs = new ArrayList<>();
    /** Open popup menus, the last one on top. */
    public final List<android.widget.PopupMenu> menus = new ArrayList<>();
    /** Activities started for a result: {intent, request code}. */
    public final List<Object[]> launches = new ArrayList<>();
    /** False: the phone has no system document picker. */
    public boolean pickers = true;
    /** True: every file write fails, as on a full disk. */
    public boolean full = false;
    /** The file writes that still succeed before the disk is full (-1: no limit). */
    public int writesLeft = -1;
    /** The app's bundled assets (name to text): the release build bundles the report route of the test service. */
    public final Map<String, String> assets = new HashMap<>(Map.of("report-endpoint.txt", "https://reports.example.test/org/team/mr-code/-/issues/report"));
    /** Apps that offer a report directory: their meta-data. */
    public final List<android.os.Bundle> directories = new ArrayList<>();
    /** The documents a picker can return (fake.Documents). */
    public final Documents documents = new Documents();

    private Device() {
        // The held answers of the test computer count for the newest app process (fake.Network).
        java.util.function.Consumer<Boolean> holding = this::holding;
        System.getProperties().put("journey.holding", holding);
    }

    public File storage() {
        File dir = new File(System.getProperty("journey.device"));
        dir.mkdirs();
        return dir;
    }

    public void post(Runnable r) { synchronized (queue) { queue.add(r); queue.notifyAll(); } }
    /** A delayed main thread task: it never runs in a journey, as no journey moves the clock that far. */
    public void postDelayed(Runnable r) { synchronized (queue) { delayed.add(r); } }

    /** Runs the main queue until it is empty and no background task can still post to it. */
    public void settle() {
        if (Thread.currentThread() != main) throw new IllegalStateException("settle() runs on the step's main thread");
        while (true) {
            Runnable r;
            synchronized (queue) {
                while (queue.isEmpty() && busy > held) {
                    try { queue.wait(); } catch (InterruptedException e) { throw new IllegalStateException(e); }
                }
                r = queue.poll();
                if (r == null) return;
            }
            r.run();
        }
    }

    /** Runs only the main thread tasks queued now. Background tasks go on. */
    public void drain() {
        while (true) {
            Runnable r;
            synchronized (queue) { r = queue.poll(); }
            if (r == null) return;
            r.run();
        }
    }

    void begin() { synchronized (queue) { busy++; } }
    void end() { synchronized (queue) { busy--; queue.notifyAll(); } }
    void holding(boolean on) { synchronized (queue) { held += on ? 1 : -1; queue.notifyAll(); } }

    private static final ThreadFactory THREADS = r -> {
        Thread t = new Thread(Thread.currentThread().getThreadGroup(), r, "app-background");
        t.setDaemon(true);
        return t;
    };

    /** An executor whose tasks settle() waits for. */
    static ExecutorService tracked(int threads) {
        ExecutorService inner = Executors.newFixedThreadPool(threads, THREADS);
        return new AbstractExecutorService() {
            public void execute(Runnable task) {
                now.begin();
                try {
                    inner.execute(() -> { try { task.run(); } finally { now.end(); } });
                } catch (RuntimeException e) { now.end(); throw e; }
            }
            public void shutdown() { inner.shutdown(); }
            public List<Runnable> shutdownNow() { return inner.shutdownNow(); }
            public boolean isShutdown() { return inner.isShutdown(); }
            public boolean isTerminated() { return inner.isTerminated(); }
            public boolean awaitTermination(long t, TimeUnit u) throws InterruptedException { return inner.awaitTermination(t, u); }
        };
    }

    // The test build of the released classes calls these in place of the JDK (journeys.Tamed).
    public static ExecutorService newSingleThreadExecutor() { return tracked(1); }
    public static ExecutorService newFixedThreadPool(int n) { return tracked(n); }
    /** Thread.start() of the released code: the thread runs as a tracked background task. */
    public static void start(Thread thread) {
        now.begin();
        Thread t = THREADS.newThread(() -> { try { thread.run(); } finally { now.end(); } });
        t.start();
    }
}
