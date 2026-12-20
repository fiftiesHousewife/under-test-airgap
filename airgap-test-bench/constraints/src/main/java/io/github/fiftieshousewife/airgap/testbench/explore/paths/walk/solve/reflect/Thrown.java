package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.Locale;

// What the application's method threw when the solve ran it: a value of its own, so a condition on it can tell
public final class Thrown {

    private final Throwable t;

    @SuppressFBWarnings(value = "EI_EXPOSE_REP2",
            justification = "Keeps the application's own exception, to report what it threw")
    public Thrown(final Throwable t) {
        this.t = t;
    }

    @Override
    public String toString() {
        return String.format(Locale.ROOT, "threw %s: %s", t.getClass().getName(), t.getMessage());
    }
}
