package journeys;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.util.*;

/**
 * A small runner for the story journeys of the Android client on the host JVM.
 * - Each step is a static method. Its title starts with the scenario step id.
 * - Each step runs in a fresh class loader and a fresh phone storage folder, so the app's static state starts empty,
 *   as after a force-stop, and no draft, history, key or preference is left from another step.
 * - Each step runs on its own thread, the step's main thread, in its own thread group.
 * - No sleeps, timed waits, retries or wall clock. A wait ends on an event (fake.Device.settle). Each step runs on the
 *   fixed date 2026-12-15 12:00 in America/Denver, locale en-US: the test build of the released classes reads the
 *   journey clock (Clocked.java, fake.Clock), and the runner refuses another time zone or locale.
 * - expectFailure(id, reason, body): a known bug in the release. It passes only while the bug is there.
 * - No network: every http and https request goes to the step's fake network (fake.Network), or fails.
 *
 *   java -cp <classes> journeys.Journey <JourneyClass>... [--step <id>]...
 */
public final class Journey {
    public static final class Step {
        final String title, method;
        public Step(String title, String method) { this.title = title; this.method = method; }
        String id() { return title.split(" ", 2)[0]; }
    }

    public interface Body { void run() throws Exception; }

    /** A failed check: the only error that expectFailure accepts as the known bug. */
    public static final class Failed extends AssertionError {
        public Failed(String message) { super(message); }
    }

    public static void check(boolean ok, String what) { if (!ok) throw new Failed(what); }

    public static void same(Object expected, Object actual, String what) {
        if (!Objects.equals(expected, actual)) throw new Failed(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    public static void expectFailure(String id, String reason, Body body) throws Exception {
        try {
            body.run();
        } catch (Failed known) {
            System.out.println("    expected failure " + id + " (" + reason + "): " + known.getMessage());
            return;
        }
        throw new AssertionError(id + " now passes: the known bug is fixed. Remove expectFailure for this step. (" + reason + ")");
    }

    /**
     * Runs one static method of a journey in a new class loader: a new app process on the same phone storage, as after
     * the system ends the process, a reboot or an app update. The fake network stays: it is a server, not the app.
     */
    public static Object inNewProcess(Class<?> journey, String method) throws Exception {
        try (URLClassLoader loader = new URLClassLoader(classPath(), ClassLoader.getPlatformClassLoader())) {
            Method m = loader.loadClass(journey.getName()).getDeclaredMethod(method);
            m.setAccessible(true);
            return m.invoke(null);
        } catch (InvocationTargetException e) {
            Throwable cause = e.getCause();
            if (cause != null && cause.getClass().getName().equals(Failed.class.getName())) throw new Failed(cause.getMessage());
            if (cause instanceof Exception) throw (Exception) cause;
            throw new AssertionError(cause);
        }
    }

    public static final long NOW = java.time.LocalDateTime.of(2026, 12, 15, 12, 0)
        .atZone(java.time.ZoneId.of("America/Denver")).toInstant().toEpochMilli();

    public static void main(String[] args) throws Exception {
        if (!TimeZone.getDefault().getID().equals("America/Denver") || !Locale.getDefault().equals(Locale.US))
            throw new IllegalStateException("The journeys need -Duser.timezone=America/Denver -Duser.language=en -Duser.country=US: run test/run-journeys.sh");
        List<String> classes = new ArrayList<>(), only = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--step")) only.add(args[++i]);
            else classes.add(args[i]);
        }
        java.security.Security.insertProviderAt(new fake.AndroidKeyStore(), 1);
        URL.setURLStreamHandlerFactory(new fake.Wire());
        System.setProperty("journey.now", Long.toString(NOW));
        URL[] path = classPath();
        int passed = 0, failed = 0;
        for (String name : classes) {
            Class<?> listing = Class.forName(name);
            Step[] steps = (Step[]) listing.getField("STEPS").get(null);
            for (Step step : steps) {
                if (!only.isEmpty() && !only.contains(step.id())) continue;
                File device = Files.createTempDirectory("journey-phone").toFile();
                System.setProperty("journey.device", device.getPath());
                System.getProperties().remove("journey.net");
                Throwable[] error = new Throwable[1];
                try (URLClassLoader loader = new URLClassLoader(path, ClassLoader.getPlatformClassLoader())) {
                    ThreadGroup group = new ThreadGroup("app " + step.id());
                    Thread main = new Thread(group, () -> {
                        try {
                            Method m = loader.loadClass(name).getDeclaredMethod(step.method);
                            m.setAccessible(true);
                            m.invoke(null);
                        } catch (InvocationTargetException e) {
                            error[0] = e.getCause();
                        } catch (Throwable e) {
                            error[0] = e;
                        }
                    }, "main");
                    main.start();
                    main.join();
                }
                delete(device);
                if (error[0] == null) {
                    passed++;
                    System.out.println("ok " + simple(name) + " " + step.title);
                } else {
                    failed++;
                    System.out.println("not ok " + simple(name) + " " + step.title);
                    System.out.println("    " + error[0]);
                    for (StackTraceElement at : error[0].getStackTrace()) {
                        if (at.getClassName().startsWith("jdk.internal") || at.getClassName().startsWith("java.lang.reflect")) break;
                        System.out.println("      at " + at);
                    }
                }
            }
        }
        System.out.println("# journeys: " + passed + " passed, " + failed + " failed");
        // The app's executors do not end by themselves: exit here.
        System.exit(failed > 0 || passed == 0 ? 1 : 0);
    }

    private static void delete(File f) {
        File[] children = f.listFiles();
        if (children != null) for (File c : children) delete(c);
        f.delete();
    }

    private static String simple(String name) { return name.substring(name.lastIndexOf('.') + 1); }

    private static URL[] classPath() throws Exception {
        String[] parts = System.getProperty("java.class.path").split(File.pathSeparator);
        URL[] urls = new URL[parts.length];
        for (int i = 0; i < parts.length; i++) urls[i] = new File(parts[i]).toURI().toURL();
        return urls;
    }
}
