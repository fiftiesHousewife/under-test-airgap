package io.github.fiftieshousewife.airgap.agent.jdbc;

/**
 * Whether the current thread is serving an HTTP request: inside a servlet container's filter chain or a servlet's
 * {@code service}, counted, so a request forwarded or included inside another leaves the thread serving until the
 * outermost ends. In a test bench run each statement run while serving is marked as the request's in the SQL record, so
 * the explorer leaves out what a scheduled job or an event handler runs on another thread at the same time.
 */
public final class ServingThreads {

    private static final ThreadLocal<int[]> DEPTH = ThreadLocal.withInitial(() -> new int[1]);

    private ServingThreads() {
    }

    /** Called as a request enters a filter chain or a servlet's service. */
    public static void entered() {
        DEPTH.get()[0]++;
    }

    /** Called as it leaves, by a return or a throw. */
    public static void left() {
        final int[] depth = DEPTH.get();
        depth[0] = Math.max(0, depth[0] - 1);
    }

    static boolean isServing() {
        return DEPTH.get()[0] > 0;
    }
}
