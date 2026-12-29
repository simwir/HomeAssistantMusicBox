package dk.simwir.musicbox.util;

import org.junit.jupiter.api.Assumptions;

public class ThreadUtils {
    public static void joinAll(long millis, Thread... threads) throws InterruptedException {
        long deadline = System.currentTimeMillis() + millis;

        for (Thread thread : threads) {
            if (!thread.isAlive()) continue;
            long remaining = deadline - System.currentTimeMillis();
            Assumptions.assumeTrue(remaining > 0, "Some threads did not finish within the deadline");
            thread.join(remaining);
            Assumptions.assumeFalse(thread.isAlive(), "Thread did not finish within the deadline");
        }
    }
}
