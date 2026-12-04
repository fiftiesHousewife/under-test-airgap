package io.github.fiftieshousewife.airgap.dialects.calls;

import java.lang.reflect.InvocationTargetException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

// A null gives a primitive getter zero or false, as JDBC does; getObject gives a number when the text reads as one.
final class OutValues {

    private static final Map<Class<?>, Function<String, Object>> BY_TYPE = new HashMap<>();

    static {
        BY_TYPE.put(String.class, text -> text);
        BY_TYPE.put(int.class, text -> new BigDecimal(text).intValue());
        BY_TYPE.put(long.class, text -> new BigDecimal(text).longValue());
        BY_TYPE.put(short.class, text -> new BigDecimal(text).shortValue());
        BY_TYPE.put(byte.class, text -> new BigDecimal(text).byteValue());
        BY_TYPE.put(double.class, text -> new BigDecimal(text).doubleValue());
        BY_TYPE.put(float.class, text -> new BigDecimal(text).floatValue());
        BY_TYPE.put(boolean.class, text -> "true".equals(text) || "1".equals(text));
        BY_TYPE.put(BigDecimal.class, BigDecimal::new);
        BY_TYPE.put(byte[].class, text -> text.getBytes(StandardCharsets.UTF_8));
        BY_TYPE.put(Object.class, text -> isNumber(text) ? new BigDecimal(text) : text);
    }

    private OutValues() {
    }

    static Object as(final String text, final Class<?> type) throws ReflectiveOperationException {
        if (text == null) {
            return nullAs(type);
        }
        final Function<String, Object> made = BY_TYPE.get(type);
        return made != null ? made.apply(text) : parsed(text, type);
    }

    private static Object nullAs(final Class<?> type) {
        if (type == boolean.class) {
            return Boolean.FALSE;
        }
        return type.isPrimitive() && BY_TYPE.containsKey(type) ? BY_TYPE.get(type).apply("0") : null;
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
