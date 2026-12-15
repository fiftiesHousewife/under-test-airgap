package io.github.fiftieshousewife.airgap.localstart.answers;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.Period;
import java.time.Year;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.Currency;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

// A plausible value for a type that isn't an object or a list: text named after its property, 1, 1.5, true, 'a', an
// enum's first constant, or a date, time, ID, address, locale or currency; null for anything else. Each builder writes
// it as its library writes that type, so it reads back.
final class Examples {

    private static final Instant WHEN = Instant.parse("2024-01-15T10:30:00Z");
    private static final List<Class<?>> WHOLE = Arrays.asList(int.class, long.class, short.class, byte.class,
            Integer.class, Long.class, Short.class, Byte.class, BigInteger.class);
    private static final List<Class<?>> BOOLEAN = Arrays.asList(boolean.class, Boolean.class);
    private static final List<Class<?>> CHARACTER = Arrays.asList(char.class, Character.class);
    private static final Map<Class<?>, Object> OF_ITS_OWN = examples();

    private Examples() {
    }

    private static Map<Class<?>, Object> examples() {
        final Map<Class<?>, Object> examples = new HashMap<>();
        examples.put(Instant.class, WHEN);
        examples.put(LocalDate.class, LocalDate.of(2024, 1, 15));
        examples.put(LocalDateTime.class, LocalDateTime.of(2024, 1, 15, 10, 30));
        examples.put(LocalTime.class, LocalTime.of(10, 30));
        examples.put(OffsetDateTime.class, OffsetDateTime.of(2024, 1, 15, 10, 30, 0, 0, ZoneOffset.UTC));
        examples.put(ZonedDateTime.class, ZonedDateTime.of(2024, 1, 15, 10, 30, 0, 0, ZoneOffset.UTC));
        examples.put(Duration.class, Duration.ofMinutes(5));
        examples.put(Period.class, Period.ofDays(1));
        examples.put(Year.class, Year.of(2024));
        examples.put(YearMonth.class, YearMonth.of(2024, 1));
        examples.put(Date.class, Date.from(WHEN));
        examples.put(UUID.class, UUID.fromString("123e4567-e89b-12d3-a456-426614174000"));
        examples.put(URI.class, URI.create("http://stand-in.example.invalid/"));
        examples.put(Locale.class, Locale.UK);
        examples.put(Currency.class, Currency.getInstance("GBP"));
        return examples;
    }

    // name: the property's name, which text is named after
    static Object of(final Class<?> type, final String name) {
        if (CharSequence.class.isAssignableFrom(type)) {
            return name;
        }
        final Object primitive = primitive(type);
        return primitive != null ? primitive : other(type);
    }

    // An enum's first constant, or a value of a type of its own, or a fraction
    private static Object other(final Class<?> type) {
        if (type.isEnum()) {
            final Object[] constants = type.getEnumConstants();
            return constants.length == 0 ? null : constants[0];
        }
        return OF_ITS_OWN.containsKey(type) ? OF_ITS_OWN.get(type) : fraction(type);
    }

    private static Object primitive(final Class<?> type) {
        if (WHOLE.contains(type)) {
            return 1;
        }
        if (BOOLEAN.contains(type)) {
            return Boolean.TRUE;
        }
        return CHARACTER.contains(type) ? 'a' : null;
    }

    // Any other number, such as a double or a BigDecimal, as a fraction most number types read
    private static Object fraction(final Class<?> type) {
        final boolean number = Number.class.isAssignableFrom(type) || type == double.class || type == float.class;
        return number ? new BigDecimal("1.5") : null;
    }
}
