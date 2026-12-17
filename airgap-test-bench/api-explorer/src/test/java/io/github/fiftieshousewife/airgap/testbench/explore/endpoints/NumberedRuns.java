package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

// The prefix of each isolated run's request ids in a test, run1, run2 and on, as a drive's ServerFaults gives them
public final class NumberedRuns implements Supplier<String> {

    private final AtomicInteger runs = new AtomicInteger();

    @Override
    public String get() {
        return String.format(Locale.ROOT, "run%d", runs.incrementAndGet());
    }
}
