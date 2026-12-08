package io.github.fiftieshousewife.airgap.dialects;

import java.lang.reflect.Method;
import java.util.concurrent.Callable;

// The airgap agent's mark for its own work, when the agent is attached: a stand-in reached through airgap's own driver,
// not through the agent, still does work of its own, such as writing out a table's data, which the agent's hooks must
// neither record nor check. The agent's classes are on the bootstrap class path; with no agent there is no mark.
final class AgentsOwnWork {

    private static final Object[] MARK = marked();

    private AgentsOwnWork() {
    }

    static <T> T unrecorded(final Callable<T> work) throws Exception {
        if (MARK.length == 0) {
            return work.call();
        }
        ((Method) MARK[1]).invoke(MARK[0]);
        try {
            return work.call();
        } finally {
            ((Method) MARK[2]).invoke(MARK[0]);
        }
    }

    // The agent's OwnWork and its starts and ends methods; none when no agent is attached
    private static Object[] marked() {
        try {
            final Object ownWork = Class.forName("io.github.fiftieshousewife.airgap.agent.Gate", true, null)
                    .getMethod("ownWork").invoke(null);
            return new Object[] {ownWork, ownWork.getClass().getMethod("starts"), ownWork.getClass().getMethod("ends")};
        } catch (ReflectiveOperationException | LinkageError absent) {
            return new Object[0];
        }
    }
}
