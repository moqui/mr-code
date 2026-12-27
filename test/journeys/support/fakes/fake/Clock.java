package fake;

import java.util.Random;
import java.util.UUID;

/**
 * The phone's clock in a journey. The released classes read it in place of the system clock: the test build rewrites
 * their calls of System.currentTimeMillis, System.nanoTime and UUID.randomUUID to these methods (journeys.Tamed).
 * It shows the fixed time of the step (system property journey.now, epoch milliseconds) and never moves: no journey
 * waits for time. randomUUID is seeded, so each run makes the same ids.
 */
public final class Clock {
    private static final long at = Long.parseLong(System.getProperty("journey.now"));
    private static final Random random = new Random(20261215L);
    public static long currentTimeMillis() { return at; }
    public static long nanoTime() { return at * 1_000_000L; }
    public static synchronized UUID randomUUID() {
        long hi = (random.nextLong() & ~0xF000L) | 0x4000L, lo = (random.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(hi, lo);
    }
}
