package io.github.fiftieshousewife.airgap.dialects.recorded;

import java.time.temporal.TemporalAccessor;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.UUID;

// The text of a value bound or read: only plain values, numbers, text, booleans, dates and the like, each cut to
// LONGEST characters; null for anything else, such as a stream or bytes, which is never read
final class Texts {

    static final int LONGEST = 200;
    private static final List<Class<?>> PLAIN = Arrays.asList(CharSequence.class, Number.class, Boolean.class,
            Character.class, Enum.class, Date.class, TemporalAccessor.class, UUID.class);

    private Texts() {
    }

    static String of(final Object value) {
        if (value == null || PLAIN.stream().noneMatch(type -> type.isInstance(value))) {
            return null;
        }
        final String text = String.valueOf(value);
        return text.length() > LONGEST ? text.substring(0, LONGEST) : text;
    }

    static String typeOf(final Object value) {
        return value == null ? null : value.getClass().getSimpleName();
    }
}
