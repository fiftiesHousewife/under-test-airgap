package io.github.fiftieshousewife.airgap.dialects.calls;

import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

// A null gives a primitive getter zero or false, as JDBC does; getObject gives a number when the text reads as one.
final class OutValues {

    private static final Map<Class<?>, Function<String, Object>> AS = new HashMap<>();

    static {
        AS.put(String.class, text -> text);
        AS.put(int.class, text -> new BigDecimal(text).intValue());
        AS.put(long.class, text -> new BigDecimal(text).longValue());
        AS.put(short.class, text -> new BigDecimal(text).shortValue());
        AS.put(byte.class, text -> new BigDecimal(text).byteValue());
        AS.put(double.class, text -> new BigDecimal(text).doubleValue());
        AS.put(float.class, text -> new BigDecimal(text).floatValue());
        AS.put(boolean.class, text -> "true".equals(text) || "1".equals(text));
        AS.put(BigDecimal.class, BigDecimal::new);
        AS.put(byte[].class, text -> text.getBytes(StandardCharsets.UTF_8));
        AS.put(Object.class, text -> isNumber(text) ? new BigDecimal(text) : text);
    }

    private OutValues() {
    }

    static Object as(final String text, final Class<?> type) throws ReflectiveOperationException {
        if (text == null) {
            return nullAs(type);
        }
        final Function<String, Object> made = AS.get(type);
        return made != null ? made.apply(text) : parsed(text, type);
    }

    private static Object nullAs(final Class<?> type) {
        if (type == boolean.class) {
            return Boolean.FALSE;
        }
        return type.isPrimitive() && AS.containsKey(type) ? AS.get(type).apply("0") : null;
    }

    // A JDBC date, time or timestamp, by its own valueOf
    private static Object parsed(final String text, final Class<?> type) throws ReflectiveOperationException {
        try {
            return type.getMethod("valueOf", String.class).invoke(null, text);
        } catch (InvocationTargetException wrong) {
            throw new IllegalArgumentException("not a " + type.getSimpleName() + ": " + text, wrong.getCause());
        }
    }

    private static boolean isNumber(final String text) {
        try {
            return new BigDecimal(text).signum() >= -1;
        } catch (NumberFormatException notOne) {
            return false;
        }
    }
}
