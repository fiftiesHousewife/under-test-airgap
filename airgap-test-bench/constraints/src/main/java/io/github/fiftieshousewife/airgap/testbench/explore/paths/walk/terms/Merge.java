package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import lombok.AccessLevel;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Objects;
import lombok.Getter;

@Getter
@SuppressWarnings("serial")
@SuppressFBWarnings(value = "EI_EXPOSE_REP2",
        justification = "A term is never changed once built, and the walk shares its parts rather than copy them")
public final class Merge extends Term {

    private static final long serialVersionUID = 2L;
    private final List<Term> values;
    private final List<List<List<Condition>>> when;
    @Getter(AccessLevel.NONE)
    private final int hash;

    public Merge(final List<Term> values, final List<List<List<Condition>>> when) {
        this.values = values;
        this.when = when;
        this.hash = Terms.hashOf(values, when);
    }

    public Merge(final List<Term> values) {
        this(values, null);
    }

    @Override
    public boolean equals(final Object o) {
        if (o == this) {
            return true;
        }
        return o instanceof Merge && ((Merge) o).hash == hash
                && ((Merge) o).values.equals(values) && Objects.equals(((Merge) o).when, when);
    }

    @Override
    public int hashCode() {
        return hash;
    }

    @Override
    public String toString() {
        return when == null ? "phi" + values : "gate" + values;
    }
}
