package io.github.fiftieshousewife.airgap.dialects.calls;

import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

/**
 * An out parameter's value as a stub writes it, given as the type the application's getter returns: a number as any
 * number, a boolean from true or 1, a date, time or timestamp from its JDBC text form, bytes as the text's; for
 * {@code getObject}, a number if it reads as one, else the text. A null gives a primitive getter zero or false, as JDBC
 * does.
 */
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
            return type == boolean.class ? Boolean.FALSE : AS.containsKey(type) && type.isPrimitive()
                    ? AS.get(type).apply("0") : null;
        }
        final Function<String, Object> made = AS.get(type);
        return made != null ? made.apply(text) : parsed(text, type);
    }

    // A date, time or timestamp of JDBC's, made by its own valueOf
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
