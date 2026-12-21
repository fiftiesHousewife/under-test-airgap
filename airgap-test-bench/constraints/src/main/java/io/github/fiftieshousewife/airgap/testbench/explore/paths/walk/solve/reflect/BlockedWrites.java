package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/**
 * The application's calls the solve ran that tried to change rows, each with the statement the airgap agent blocked.
 * While the solve runs, the agent lets its thread only read the database, so such a call ends with the agent's
 * exception before its statement is sent; the condition that called it is undecided, and the call is reported here as
 * a write blocked, not as a value the solve could not work out.
 */
public final class BlockedWrites {

    static final String BLOCKED = "io.github.fiftieshousewife.airgap.agent.readonly.ReadOnlyThreads$Blocked";

    private final Map<String, String> blockedCalls = Collections.synchronizedMap(new TreeMap<>());
    private final String blocked;

    BlockedWrites() {
        this(BLOCKED);
    }

    BlockedWrites(final String blocked) {
        this.blocked = blocked;
    }

    /**
     * @param call the method run, as its class and name
     * @param thrown what the method threw
     * @return unknown for a call the agent blocked from changing rows, else what the throw means to the solve
     */
    public Object outcome(final String call, final Throwable thrown) {
        for (Throwable c = thrown; c != null; c = c.getCause()) {
            if (blocked.equals(c.getClass().getName())) {
                blockedCalls.putIfAbsent(call, c.getMessage());
                return Outcomes.UNKNOWN;
            }
        }
        return Reflected.thrown(thrown);
    }

    /** @return each call that tried to change rows, with what the agent blocked */
    public Map<String, String> byCall() {
        return Collections.unmodifiableMap(blockedCalls);
    }
}
