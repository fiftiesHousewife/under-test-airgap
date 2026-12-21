package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import lombok.AccessLevel;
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

    /** @return whether each of its values that is known passes the test */
    public boolean isEach(final Predicate<Term> test) {
        return values.stream()
                .filter(Objects::nonNull)
                .allMatch(test);
    }

    // Its values and the conditions each is taken under
    @Override
    public Term withParts(final UnaryOperator<Term> f) {
        final List<Term> vs = Branches.each(values, x -> part(f, x));
        final List<List<List<Condition>>> w = when == null ? null
                : Branches.whenEach(when, c -> Terms.interned(c.on(part(f, c.getLeft()), part(f, c.getRight()))));
        return vs == values && Objects.equals(w, when) ? this : new Merge(vs, w);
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
