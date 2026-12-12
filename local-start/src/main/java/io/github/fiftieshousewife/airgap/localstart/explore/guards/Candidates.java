package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

// A constant read from the code, as a field of a type holds it: a number as a whole number of the field's size, text
// as text; nothing for another type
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

    static Optional<Object> as(final Object constant, final Class<?> type) {
        if (constant instanceof Number) {
            return number((Number) constant, type);
        }
        return constant instanceof String && type == String.class ? Optional.of(constant) : Optional.empty();
    }

    private static Optional<Object> number(final Number constant, final Class<?> type) {
        return Optional.ofNullable(NUMBERS.get(type)).map(made -> made.apply(constant));
    }
}
