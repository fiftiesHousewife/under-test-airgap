package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.analysis;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Terms;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Unknown;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Conditions repeated in a path, and conditions that can't hold together. */
public final class Contradictions {

    private static final Map<String, String> OPPOSITE = opposites();

    private Contradictions() {
    }

    /** @return the conditions with each repeated one kept once, at its last place */
    public static List<Condition> merged(final List<Condition> tagged) {
        final Map<Condition, Condition> by = new LinkedHashMap<>();
        for (int k = tagged.size() - 1; k >= 0; k--) {
            final Condition c = tagged.get(k);
            final Condition seen = by.get(c);
            by.put(c, seen == null ? c : seen);
        }
        final List<Condition> conds = new ArrayList<>(by.values());
        Collections.reverse(conds);
        return conds;
    }

    /** @return whether one operator is the other's opposite */
    public static boolean contradicts(final String x, final String y) {
        return OPPOSITE.containsKey(x) && OPPOSITE.get(x).equals(y);
    }

    private static Map<String, String> opposites() {
        final Map<String, String> opposite = new HashMap<>();
        opposite.put("==", "!=");
        opposite.put("<", ">=");
        opposite.put(">", "<=");
        return opposite;
    }

    /** @return the condition that holds where this one doesn't, or null for an operator with no opposite here */
    public static Condition negated(final Condition c) {
        final String not = OPPOSITE.containsKey(c.getOperator()) ? OPPOSITE.get(c.getOperator())
                : OPPOSITE.entrySet()
                        .stream()
                        .filter(e -> e.getValue().equals(c.getOperator()))
                        .map(Map.Entry::getKey)
                        .findFirst()
                        .orElse(null);
        return not == null ? null : new Condition(not, c.getLeft(), c.getRight());
    }

    /**
     * @return whether any two of the conditions compare the same terms with opposite operators; never for terms holding
     *     a value not known, as two values not known may differ though they read the same
     */
    public static boolean contradicts(final List<Condition> conds) {
        final List<Condition> known = conds.stream()
                .filter(c -> !holdsUnknown(c))
                .collect(Collectors.toList());
        return known.stream().anyMatch(c -> known.stream().anyMatch(d -> opposed(c, d)));
    }

    private static boolean holdsUnknown(final Condition c) {
        return Stream.of(c.getLeft(), c.getRight()).anyMatch(t -> Terms.within(t).anyMatch(Unknown.class::isInstance));
    }

    private static boolean opposed(final Condition c, final Condition d) {
        return c.getLeft().equals(d.getLeft()) && c.getRight() != null && c.getRight().equals(d.getRight())
                && contradicts(c.getOperator(), d.getOperator());
    }
}
