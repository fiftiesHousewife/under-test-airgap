package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

    /**
     * @param values each value, in the order of their conditions
     * @param when the conditions each value is taken under, or null where they aren't known
     * @return the value where all are the same, otherwise a merge of each distinct value, taken under the conditions of
     *     every value equal to it
     */
    public static Term of(final List<Term> values, final List<List<List<Condition>>> when) {
        final Map<Term, List<List<Condition>>> ways = new LinkedHashMap<>();
        for (int k = 0; k < values.size(); k++) {
            ways.computeIfAbsent(values.get(k), ignored -> new ArrayList<>())
                    .addAll(when == null ? Collections.emptyList() : when.get(k));
        }
        if (ways.size() == 1) {
            return ways.keySet().iterator().next();
        }
        return new Merge(new ArrayList<>(ways.keySet()), when == null ? null : new ArrayList<>(ways.values()));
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
        return when == null ? "anyOf" + values : "either" + values;
    }
}
