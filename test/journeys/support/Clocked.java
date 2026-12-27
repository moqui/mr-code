package journeys;

import java.io.IOException;
import java.nio.file.*;
import java.util.Map;
import java.util.TreeMap;
import org.objectweb.asm.*;

/**
 * The test build of the released classes: their class files (not the sources) call the journey's phone in place of
 * the JDK for the clock, random ids and threads.
 * - System.currentTimeMillis(), System.nanoTime(): fake.Clock, a fixed time.
 * - UUID.randomUUID(): fake.Clock.randomUUID, a seeded generator, so each run makes the same ids.
 * - Executors.newSingleThreadExecutor(), Executors.newFixedThreadPool(n), Thread.start(): fake.Device, so a journey
 *   knows when the app's background work has ended (Device.settle) and needs no timed wait.
 * Uses ASM (pinned in test/run-journeys.sh).
 *
 *   java -cp <asm.jar>:<this> journeys.Clocked <classes folder>
 */
public final class Clocked {
    private static final Map<String, String[]> CALLS = Map.of(
        "java/lang/System.currentTimeMillis()J", new String[]{"fake/Clock", "currentTimeMillis"},
        "java/lang/System.nanoTime()J", new String[]{"fake/Clock", "nanoTime"},
        "java/util/UUID.randomUUID()Ljava/util/UUID;", new String[]{"fake/Clock", "randomUUID"},
        "java/util/concurrent/Executors.newSingleThreadExecutor()Ljava/util/concurrent/ExecutorService;", new String[]{"fake/Device", "newSingleThreadExecutor"},
        "java/util/concurrent/Executors.newFixedThreadPool(I)Ljava/util/concurrent/ExecutorService;", new String[]{"fake/Device", "newFixedThreadPool"});

    public static void main(String[] args) throws IOException {
        Map<String, Integer> count = new TreeMap<>();
        try (var files = Files.walk(Path.of(args[0]))) {
            for (Path p : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".class"))::iterator) {
                ClassReader reader = new ClassReader(Files.readAllBytes(p));
                ClassWriter writer = new ClassWriter(reader, 0);
                boolean[] changed = {false};
                reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
                    @Override public MethodVisitor visitMethod(int access, String name, String desc, String sig, String[] ex) {
                        return new MethodVisitor(Opcodes.ASM9, super.visitMethod(access, name, desc, sig, ex)) {
                            @Override public void visitMethodInsn(int op, String owner, String method, String d, boolean itf) {
                                String key = owner + "." + method + d;
                                if (op == Opcodes.INVOKEVIRTUAL && owner.equals("java/lang/Thread") && method.equals("start") && d.equals("()V")) {
                                    count.merge("Thread.start", 1, Integer::sum);
                                    changed[0] = true;
                                    super.visitMethodInsn(Opcodes.INVOKESTATIC, "fake/Device", "start", "(Ljava/lang/Thread;)V", false);
                                    return;
                                }
                                String[] to = op == Opcodes.INVOKESTATIC ? CALLS.get(key) : null;
                                if (to == null) { super.visitMethodInsn(op, owner, method, d, itf); return; }
                                count.merge(owner.substring(owner.lastIndexOf('/') + 1) + "." + method, 1, Integer::sum);
                                changed[0] = true;
                                super.visitMethodInsn(op, to[0], to[1], d, false);
                            }
                        };
                    }
                }, 0);
                if (changed[0]) Files.write(p, writer.toByteArray());
            }
        }
        if (!count.containsKey("System.nanoTime") || !count.containsKey("Thread.start"))
            throw new IllegalStateException("The released classes no longer read the clock or start a thread as expected: " + count);
        System.out.println("# clock and threads: the released classes use the journey phone for " + count);
    }
}
