package fake;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.*;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.function.Function;

/**
 * The network of one step: the test computer that serves the Workbench descriptor, and the report service. Each
 * request is logged. A step sets how the descriptor answers (an HTTP status and body, a network failure, a slow
 * reply) and can hold an answer until it releases it: the app's check then waits, as on a slow network, with no timer.
 */
public final class Network {
    public static final String DESCRIPTOR = "/.well-known/moqui/agent-code";
    public static final class Request {
        public final String method, url, body; public final boolean redirects; public final int connectTimeout, readTimeout;
        Request(String[] r) { method = r[0]; url = r[1]; body = r[2]; redirects = Boolean.parseBoolean(r[3]); connectTimeout = Integer.parseInt(r[4]); readTimeout = Integer.parseInt(r[5]); }
        public String path() { return URI.create(url).getPath(); }
        public String host() { return URI.create(url).getRawAuthority(); }
        @Override public String toString() { return method + " " + url; }
    }
    public final List<Request> requests = Collections.synchronizedList(new ArrayList<>());
    /** The answer of the descriptor: {status, body}, or null for a network failure. */
    public volatile String[] descriptor = {"200", valid("env-alpha")};
    /** The kind of network failure when descriptor is null: "unreachable" or "timeout". */
    public volatile String failure = "unreachable";
    /** The answer of the report service: a Function of the request body to {status, body}. */
    public volatile Function<String, String[]> reports = body -> new String[]{"503", ""};
    private CountDownLatch hold;
    private final List<java.util.function.Consumer<Boolean>> waiting = new ArrayList<>();

    public static String valid(String environment) {
        return "{\"protocol\":1,\"environmentId\":\"" + environment + "\",\"capabilities\":{\"moquiNativeEngine\":true}}";
    }

    public Network install() {
        Function<String[], String[]> route = this::answer;
        System.getProperties().put("journey.net", route);
        Runnable hold = this::hold, release = this::release;
        System.getProperties().put("journey.hold", hold);
        System.getProperties().put("journey.release", release);
        return this;
    }

    /** hold() and release() of the step's network, from a later app process (another class loader). */
    public static void holdNow() { ((Runnable) System.getProperties().get("journey.hold")).run(); }
    public static void releaseNow() { ((Runnable) System.getProperties().get("journey.release")).run(); }

    /** Holds the next answers until release(). */
    public synchronized void hold() { hold = new CountDownLatch(1); }
    /** Releases the held answers. Their requests count as running again before this returns, so settle() waits for them. */
    public void release() {
        CountDownLatch h;
        List<java.util.function.Consumer<Boolean>> w;
        synchronized (this) { h = hold; hold = null; w = new ArrayList<>(waiting); waiting.clear(); }
        for (java.util.function.Consumer<Boolean> holding : w) holding.accept(false);
        if (h != null) h.countDown();
    }

    public List<Request> to(String path) {
        List<Request> out = new ArrayList<>();
        synchronized (requests) { for (Request r : requests) if (r.path().equals(path)) out.add(r); }
        return out;
    }

    String[] answer(String[] raw) {
        Request r = new Request(raw);
        requests.add(r);
        CountDownLatch h;
        synchronized (this) {
            h = hold;
            if (h != null) {
                @SuppressWarnings("unchecked")
                java.util.function.Consumer<Boolean> holding = (java.util.function.Consumer<Boolean>) System.getProperties().get("journey.holding");
                holding.accept(true);
                waiting.add(holding);
            }
        }
        if (h != null) try { h.await(); } catch (InterruptedException e) { throw new IllegalStateException(e); }
        if (r.path().equals(DESCRIPTOR)) {
            String[] d = descriptor;
            if (d == null) throw new UncheckedIOException(failure.equals("timeout") ? new SocketTimeoutException("Read timed out")
                : new ConnectException("Network is unreachable"));
            return d;
        }
        if (r.path().endsWith("/-/do/submitReport")) return reports.apply(r.body);
        return new String[]{"404", ""};
    }
}
