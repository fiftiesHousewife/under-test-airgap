package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

// Which of two rules for one field and keyword is the stricter, and a value only the looser takes. A closed set inside
// the other is the stricter, else the firmer source's, and the looser's first value outside it is the value; a lower
// bound the higher, an upper bound the lower, the looser's bound the value, written as text of that length for a
// length; a number type stricter than text, which "x" breaks; otherwise the firmer source is held the stricter, and no
// value is written
final class Stricter {

    private static final List<String> LOWER = Arrays.asList("minimum", "exclusiveMinimum", "minLength", "minItems");
    private static final List<String> UPPER = Arrays.asList("maximum", "exclusiveMaximum", "maxLength", "maxItems");
    private static final List<String> LENGTHS = Arrays.asList("minLength", "maxLength");
    private static final List<String> NUMBERS = Arrays.asList("integer", "number");
    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,18}(\\.\\d{1,18})?");

    private Stricter() {
    }

    static Conflict of(final Rule one, final Rule other) {
        if ("enum".equals(one.getKeyword())) {
            return closedSets(one, other);
        }
        return areBounds(one, other) ? bounds(one, other) : byRank(one, other);
    }

    private static boolean areBounds(final Rule one, final Rule other) {
        final boolean bounding = LOWER.contains(one.getKeyword()) || UPPER.contains(one.getKeyword());
        return bounding && isBound(one) && isBound(other);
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

    private static Conflict closedSets(final Rule one, final Rule other) {
        final boolean oneInside = other.getValues().containsAll(one.getValues());
        final boolean otherInside = one.getValues().containsAll(other.getValues());
        final boolean oneFirmer = one.getEvidence().rank() <= other.getEvidence().rank();
        final boolean oneStricter = oneInside || !otherInside && oneFirmer;
        final Rule stricter = oneStricter ? one : other;
        final Rule looser = oneStricter ? other : one;
        final Optional<String> outside = looser.getValues().stream()
                .filter(value -> !stricter.getValues().contains(value))
                .findFirst();
        return conflict(stricter, looser, outside.orElse(null));
    }

    private static Conflict bounds(final Rule one, final Rule other) {
        final int order = new BigDecimal(first(one)).compareTo(new BigDecimal(first(other)));
        final boolean oneStricter = LOWER.contains(one.getKeyword()) ? order > 0 : order < 0;
        final Rule stricter = oneStricter ? one : other;
        final Rule looser = oneStricter ? other : one;
        final String bound = first(looser);
        return conflict(stricter, looser, LENGTHS.contains(one.getKeyword()) ? ofLength(bound) : bound);
    }

    private static String ofLength(final String bound) {
        final StringBuilder text = new StringBuilder();
        for (int each = 0; each < new BigDecimal(bound).intValue(); each++) {
            text.append('x');
        }
        return text.toString();
    }

    private static boolean isBound(final Rule rule) {
        return rule.getValues().size() == 1 && NUMBER.matcher(rule.getValues().get(0)).matches();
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
