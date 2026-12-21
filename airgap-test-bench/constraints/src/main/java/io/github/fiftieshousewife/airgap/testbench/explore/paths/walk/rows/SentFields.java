package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyRead;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Merge;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Term;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The field a condition holds for only when the body sends it: its presence read, or a gate whose values are that
 * read or false, as a check that the body is there and has the field gives.
 */
public final class SentFields {

    private SentFields() {
    }

    /** @return the field the condition needs sent, or null where it holds whether the body sends a field or not */
    public static String of(final Condition c) {
        return c.getRight() instanceof Const && RowTerms.holds(c) ? presenceOf(c.getLeft()) : null;
    }

    private static String presenceOf(final Term t) {
        if (RowTerms.isPresence(t)) {
            return BodyPaths.path((BodyRead) t);
        }
        return t instanceof Merge ? onlyPresence((Merge) t) : null;
    }

    private static String onlyPresence(final Merge gate) {
        final Set<String> fields = IntStream.range(0, gate.getValues().size())
                .filter(k -> !isFalse(gate.getValues().get(k)))
                .mapToObj(k -> branchField(gate, k))
                .collect(Collectors.toSet());
        return fields.size() == 1 && !fields.contains(null) ? fields.iterator().next() : null;
    }

    // The field a branch that isn't false needs sent: its value's presence read, or one every way into it checks
    private static String branchField(final Merge gate, final int k) {
        final Term v = gate.getValues().get(k);
        if (RowTerms.isPresence(v)) {
            return BodyPaths.path((BodyRead) v);
        }
        if (gate.getWhen() == null || gate.getWhen().get(k).isEmpty()) {
            return null;
        }
        final Set<String> everyWay = new HashSet<>(sentBy(gate.getWhen().get(k).get(0)));
        gate.getWhen().get(k).forEach(way -> everyWay.retainAll(sentBy(way)));
        return everyWay.size() == 1 ? everyWay.iterator().next() : null;
    }

    private static Set<String> sentBy(final List<Condition> way) {
        return way.stream()
                .map(SentFields::of)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
    }

    private static boolean isFalse(final Term v) {
        return v instanceof Const && RowTerms.isZero(((Const) v).getValue());
    }
}
