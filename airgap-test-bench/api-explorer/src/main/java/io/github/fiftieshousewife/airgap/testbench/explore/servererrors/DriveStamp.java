package io.github.fiftieshousewife.airgap.testbench.explore.servererrors;

import java.time.Clock;

/**
 * The prefix of a drive's request ids: the time it began, so drives against one start of the application keep records
 * of their own in the agent's files, which every drive adds to.
 */
public final class DriveStamp {

    private DriveStamp() {
    }

    /**
     * @param clock the clock the drive's time comes from
     * @return {@code d} and the time in milliseconds, in base 36
     */
    public static String of(final Clock clock) {
        return "d" + Long.toString(clock.millis(), Character.MAX_RADIX);
    }
}
