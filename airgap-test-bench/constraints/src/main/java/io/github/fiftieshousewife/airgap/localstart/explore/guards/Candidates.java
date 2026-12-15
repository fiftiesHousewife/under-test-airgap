package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

// A constant read from the code, as a field of a type holds it: a whole number as an integer of the field's size,
// text as text, true or false as a true-or-false field holds it; nothing for another type. A true-or-false field's
// candidates are both its values, whatever constants the code holds
final class Candidates {

    private static final Map<Class<?>, Function<Number, Object>> NUMBERS = new HashMap<>();

    static {
        NUMBERS.put(Integer.class, Number::intValue);
        NUMBERS.put(int.class, Number::intValue);
        NUMBERS.put(Long.class, Number::longValue);
        NUMBERS.put(long.class, Number::longValue);
        NUMBERS.put(Short.class, Number::shortValue);
        NUMBERS.put(short.class, Number::shortValue);
    }

    private Candidates() {
    }

    // The constants read from the code, and, for a true-or-false field, both values its type holds
    static List<Object> with(final List<Object> constants, final Class<?> type) {
        if (!isTrueOrFalse(type)) {
            return constants;
        }
        final List<Object> both = new ArrayList<>(constants);
        both.add(Boolean.TRUE);
        both.add(Boolean.FALSE);
        return both;
    }

    static Optional<Object> as(final Object constant, final Class<?> type) {
        if (constant instanceof Boolean) {
            return Optional.of(constant).filter(ignored -> isTrueOrFalse(type));
        }
        if (constant instanceof Number) {
            return number((Number) constant, type);
        }
        return constant instanceof String && type == String.class ? Optional.of(constant) : Optional.empty();
    }

    // A whole number as an integer field holds it; nothing for a fraction, which no integer holds
    private static Optional<Object> number(final Number constant, final Class<?> type) {
        return isWhole(constant) ? Optional.ofNullable(NUMBERS.get(type)).map(made -> made.apply(constant))
                : Optional.empty();
    }

    private static boolean isTrueOrFalse(final Class<?> type) {
        return type == boolean.class || type == Boolean.class;
    }

    private static boolean isWhole(final Number constant) {
        try {
            return new BigDecimal(constant.toString()).stripTrailingZeros().scale() <= 0;
        } catch (NumberFormatException notFinite) {
            return false;
        }
    }
}
