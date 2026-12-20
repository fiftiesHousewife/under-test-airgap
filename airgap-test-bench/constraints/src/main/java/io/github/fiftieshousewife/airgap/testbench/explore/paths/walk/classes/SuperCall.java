package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.List;

/** The call a constructor makes of its superclass's constructor: its arguments, by the constructor's parameters. */
public final class SuperCall {

    private final List<Term> arguments;
    private final String descriptor;

    @SuppressFBWarnings(value = "EI_EXPOSE_REP2",
            justification = "Never changed once built; the walk shares its arguments rather than copy them")
    public SuperCall(final List<Term> arguments, final String descriptor) {
        this.arguments = arguments;
        this.descriptor = descriptor;
    }

    @SuppressFBWarnings(value = "EI_EXPOSE_REP",
            justification = "Never changed once built; the walk shares its arguments rather than copy them")
    public List<Term> getArguments() {
        return arguments;
    }

    /** @return the superclass constructor's descriptor, or null if it calls none in the application */
    public String getDescriptor() {
        return descriptor;
    }
}
