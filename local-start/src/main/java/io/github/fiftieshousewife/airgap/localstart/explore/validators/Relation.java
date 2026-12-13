package io.github.fiftieshousewife.airgap.localstart.explore.validators;

import lombok.Value;

// How a value stands to a bound when a check fails, by its place among the conditions the JVM's branches test, in the
// order IFEQ starts: equal, not equal, less, greater or equal, greater, less or equal; and whether the two are
// decimals, whose bounds a strict comparison keeps exclusive, where a whole number's moves by one
@Value
class Relation {

    private static final int LESS = 2;
    private static final int[] MIRROR_ORDER = {0, 1, 4, 5, 2, 3};
    private static final String[] WHOLE_KEYS = {"minimum", "maximum", "maximum", "minimum"};
    private static final String[] LENGTH_KEYS = {"minLength", "maxLength", "maxLength", "minLength"};
    private static final String[] DECIMAL_KEYS = {"minimum", "exclusiveMaximum", "maximum", "exclusiveMinimum"};
    private static final int[] STEPS = {0, -1, 0, 1};

    int order;
    boolean decimal;

    static Relation whole(final int order) {
        return new Relation(order, false);
    }

    // The relation seen from the bound's side
    Relation mirrored() {
        return new Relation(MIRROR_ORDER[order], decimal);
    }

    boolean isOrdering() {
        return order >= LESS;
    }

    String key(final Origin value) {
        final String[] keys = decimal ? DECIMAL_KEYS : value.isLength() ? LENGTH_KEYS : WHOLE_KEYS;
        return keys[order - LESS];
    }

    int step() {
        return decimal ? 0 : STEPS[order - LESS];
    }
}
