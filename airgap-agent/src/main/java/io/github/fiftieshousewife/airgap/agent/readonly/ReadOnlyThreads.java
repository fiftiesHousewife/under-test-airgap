package io.github.fiftieshousewife.airgap.agent.readonly;

import io.github.fiftieshousewife.airgap.agent.Gate;

/**
 * The threads on which the database may only be read. The test bench's explorer runs the application's own code
 * inside a request to judge a body before it sends it (its solve), and that must leave the database as it was: while a
 * thread is marked, each statement it sends that could change rows, anything but a query, is blocked before it reaches
 * the driver, with {@link Blocked}. Only the solve marks a thread, for as long as it runs; every other thread, the
 * explorer's real requests among them, sends its statements as ever. Code the solve's thread hands to another thread
 * is not marked. Loaded by the bootstrap class loader, like {@link Gate}; the solve calls {@link #started} and
 * {@link #ended} by reflection, so it fails rather than run with no agent attached.
 */
public final class ReadOnlyThreads {

    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private ReadOnlyThreads() {
    }

    /** Marks this thread as one that may only read, counted, so a mark inside another ends with it. */
    public static void started() {
        DEPTH.get()[0]++;
    }

    /** Ends the mark {@link #started} made. */
    public static void ended() {
        final int[] depth = DEPTH.get();
        depth[0] = Math.max(0, depth[0] - 1);
    }

    /**
     * Called as a connection or statement is about to be sent SQL.
     *
     * @param sql the statement, as the application wrote it
     * @throws Blocked if this thread may only read and the statement could change rows
     */
    public static void check(final String sql) {
        if (DEPTH.get()[0] > 0 && !Gate.isDeciding() && !QueryText.isQuery(sql)) {
            throw new Blocked(QueryText.firstWord(sql));
        }
    }

    /** Thrown in place of sending a statement that could change rows from a thread that may only read. */
    public static final class Blocked extends RuntimeException {

        private static final long serialVersionUID = 1L;

        Blocked(final String firstWord) {
            super("airgap: a statement that could change rows (" + firstWord + ") was blocked, as the explorer's solve"
                    + " only reads", null, false, false);
        }
    }
}
