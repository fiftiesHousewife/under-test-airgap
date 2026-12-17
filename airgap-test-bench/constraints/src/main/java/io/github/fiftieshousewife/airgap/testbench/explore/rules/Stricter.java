package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.util.Arrays;
import java.util.List;

// Which of two rules for one field and keyword is the stricter, and a value only the looser takes. A closed set inside
// the other is the stricter, else the firmer source's, and the looser's first value outside it is the value; a lower
// bound the higher, an upper bound the lower, the looser's bound the value, written as text of that length for a
// length; a number type stricter than text, which "x" breaks; otherwise the firmer source is held the stricter, and no
// value is written
final class Stricter {

    private static final List<String> NUMBERS = Arrays.asList("integer", "number");

    private Stricter() {
    }

    static Conflict of(final Rule one, final Rule other) {
        return one.kind().ordered(one, other)
                .map(order -> conflict(order.getStricter(), order.getLooser(), order.getOnlyLooserTakes()))
                .orElseGet(() -> byRank(one, other));
    }

    private static Conflict byRank(final Rule one, final Rule other) {
        final boolean otherFirmer = other.getEvidence().rank() < one.getEvidence().rank();
        final Rule stricter = otherFirmer ? other : one;
        final Rule looser = otherFirmer ? one : other;
        return conflict(stricter, looser, breaksType(stricter, looser) ? "x" : null);
    }

    private static boolean breaksType(final Rule stricter, final Rule looser) {
        return "type".equals(stricter.getKeyword()) && NUMBERS.contains(first(stricter))
                && "string".equals(first(looser));
    }

    private static String first(final Rule rule) {
        return rule.getValues().isEmpty() ? "" : rule.getValues().get(0);
    }

    private static Conflict conflict(final Rule stricter, final Rule looser, final String value) {
        return Conflict.builder()
                .path(stricter.getPath())
                .keyword(stricter.getKeyword())
                .stricter(stricter)
                .looser(looser)
                .onlyLooserTakes(value)
                .build();
    }
}
