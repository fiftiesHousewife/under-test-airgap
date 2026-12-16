package io.github.fiftieshousewife.airgap.agent.comparisons;

import java.time.Instant;
import java.time.temporal.TemporalAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Map;

// A compared value as text, read only from the JDK's own types, so no code of the application's runs while it is
// recorded: text, numbers, booleans and characters as they are, an enum by its name, a date of java.time as its ISO
// text and a Date as its instant's, anything else as nothing; and
// the items a JDK collection holds, the keys of a JDK map, or an enum class's constants, at most 50
final class Shown {

    private static final int LONGEST = 200;
    private static final int MOST_ITEMS = 50;

    private Shown() {
    }

    static String of(final Object value) {
        if (value instanceof String) {
            final String text = (String) value;
            return text.length() <= LONGEST ? text : text.substring(0, LONGEST);
        }
        if (isPlain(value)) {
            return String.valueOf(value);
        }
        return value instanceof Enum ? ((Enum<?>) value).name() : dated(value);
    }

    private static String dated(final Object value) {
        if (!isTheJdks(value)) {
            return null;
        }
        if (value instanceof TemporalAccessor) {
            return value.toString();
        }
        return value instanceof Date ? Instant.ofEpochMilli(((Date) value).getTime()).toString() : null;
    }

    private static boolean isPlain(final Object value) {
        return value instanceof Number || value instanceof Boolean || value instanceof Character;
    }

    static List<String> among(final Object value) {
        if (isEnumClass(value)) {
            return items(Arrays.asList(((Class<?>) value).getEnumConstants()));
        }
        if (!isTheJdks(value)) {
            return Collections.emptyList();
        }
        if (value instanceof Map) {
            return items(((Map<?, ?>) value).keySet());
        }
        return value instanceof Collection ? items((Collection<?>) value) : Collections.<String>emptyList();
    }

    private static boolean isEnumClass(final Object value) {
        return value instanceof Class && ((Class<?>) value).isEnum();
    }

    private static boolean isTheJdks(final Object value) {
        return value != null && value.getClass().getName().startsWith("java.");
    }

    private static List<String> items(final Collection<?> values) {
        final List<String> shown = new ArrayList<>();
        for (final Object each : values) {
            final String text = of(each);
            if (text != null && shown.size() < MOST_ITEMS) {
                shown.add(text);
            }
        }
        return shown;
    }
}
