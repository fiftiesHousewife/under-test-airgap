package io.github.fiftieshousewife.airgap.agent;

import java.util.Collections;
import java.util.List;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/**
 * What's known about the thread making a call: the test it's running (or {@code null}), that test's tags, the thread
 * the test started on, and what the test allows. A thread with no test of its own may have been started during one,
 * as a cluster's, a cache's or a virtual thread is: then that test and the thread it ran on are known, and so are the
 * tests running elsewhere at the time of the call. {@link #NONE} is no test running, with nothing extra allowed.
 */
@Getter
@Builder
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public final class CallContext {

    public static final CallContext NONE = new CallContext(null, new Allowlist(Collections.<String>emptyList()));

    private final String test;
    @Builder.Default
    private final List<String> tags = Collections.emptyList();
    private final String testThread;
    private final String startedDuringTest;
    private final String startedDuringThread;
    @Builder.Default
    private final List<String> testsRunning = Collections.emptyList();
    private final Allowlist allowances;

    /**
     * A context with a test, or none, and what it allows.
     *
     * @param test the running test, as {@code class.method}, or {@code null}
     * @param allowances what the test allows, through {@code @AllowCalls}
     */
    public CallContext(final String test, final Allowlist allowances) {
        this(test, Collections.<String>emptyList(), null, null, null, Collections.<String>emptyList(), allowances);
    }
}
