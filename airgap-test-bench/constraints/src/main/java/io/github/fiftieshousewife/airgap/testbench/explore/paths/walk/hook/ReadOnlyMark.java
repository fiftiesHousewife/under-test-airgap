package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import java.util.concurrent.Callable;

// The airgap agent's mark on the solve's thread, which lets it only read the database (the agent's ReadOnlyThreads),
// set by reflection, as the agent is loaded by the bootstrap class loader. With no agent attached the solve doesn't
// run, as nothing would stop it changing rows
final class ReadOnlyMark {

    static final String THREADS = "io.github.fiftieshousewife.airgap.agent.readonly.ReadOnlyThreads";

    private ReadOnlyMark() {
    }

    static <T> T reading(final Callable<T> work) throws Exception {
        return reading(THREADS, work);
    }

    static <T> T reading(final String name, final Callable<T> work) throws Exception {
        final Class<?> threads;
        try {
            threads = Class.forName(name, true, null);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("The solve runs only with the airgap agent attached, which blocks each"
                    + " statement it sends that could change rows", e);
        }
        threads.getMethod("started").invoke(null);
        try {
            return work.call();
        } finally {
            threads.getMethod("ended").invoke(null);
        }
    }
}
