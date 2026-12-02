package io.github.fiftieshousewife.airgap.localstart.schemas;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The type chosen for a column from its evidence: the strongest evidence wins; within one family the widest type
 * (integer, then bigint); evidence of two families at the same rank is a conflict, written as text for a person to
 * choose; with only its name to go by, or no evidence at all, a person is asked too.
 */
public final class TypeChoice {

    private final String type;
    private final String ask;

    private TypeChoice(final String type, final String ask) {
        this.type = type;
        this.ask = ask;
    }

    static TypeChoice of(final Collection<Evidence> evidence) {
        final int best = evidence.stream().mapToInt(Evidence::getRank).min().orElse(Integer.MAX_VALUE);
        final List<Evidence> strongest = new ArrayList<>();
        evidence.stream().filter(each -> each.getRank() == best).forEach(strongest::add);
        if (strongest.isEmpty()) {
            return new TypeChoice(SqlTypes.TEXT, "no evidence of its type");
        }
        final Set<String> families = new LinkedHashSet<>();
        strongest.forEach(each -> families.add(SqlTypes.family(each.getType())));
        if (families.size() > 1) {
            return new TypeChoice(SqlTypes.TEXT, "seen as " + seen(strongest));
        }
        final String widest = strongest.stream().map(Evidence::getType)
                .max((one, other) -> SqlTypes.width(one) - SqlTypes.width(other)).orElse(SqlTypes.TEXT);
        return new TypeChoice(widest, best >= Evidence.NAME ? "only its name suggests " + widest : null);
    }

    private static String seen(final List<Evidence> evidence) {
        final Set<String> seen = new LinkedHashSet<>();
        evidence.forEach(each -> seen.add(each.getType() + " (" + each.getWhat() + ")"));
        return String.join(", ", seen);
    }

    /** @return the type, as written in the schema */
    public String getType() {
        return type;
    }

    /** @return why a person should choose the type, or null if the evidence is enough */
    public String getAsk() {
        return ask;
    }
}
