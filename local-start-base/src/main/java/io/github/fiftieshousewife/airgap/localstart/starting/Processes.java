package io.github.fiftieshousewife.airgap.localstart.starting;

import java.util.concurrent.TimeUnit;

/** A program the loop started, given a time to end in and ended if it doesn't, so the loop never waits for ever. */
public final class Processes {

    private Processes() {
    }

    /**
     * @param process a program the loop started
     * @param seconds how long it may take
     * @return whether it ended by itself in that time; if not, it has been ended
     * @throws InterruptedException if the build is stopped while waiting
     */
    public static boolean finished(final Process process, final long seconds) throws InterruptedException {
        if (process.waitFor(seconds, TimeUnit.SECONDS)) {
            return true;
        }
        process.destroyForcibly().waitFor();
        return false;
    }
}
