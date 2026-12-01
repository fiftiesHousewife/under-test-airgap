package io.github.fiftieshousewife.airgap.localstart.answers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.DecimalNode;
import com.fasterxml.jackson.databind.node.IntNode;
import com.fasterxml.jackson.databind.node.TextNode;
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
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

// The JSON for a value that isn't an object or a list: text named after its property, 1, 1.5, true, an enum's first
// constant, or a date, time, ID, address, locale or currency, each written as the application's Jackson writes it, so
// it reads back. Returns null for anything else.
final class SimpleValues {

    private static final Instant WHEN = Instant.parse("2024-01-15T10:30:00Z");
    private static final JsonNode WHOLE = IntNode.valueOf(1);
    private static final JsonNode FRACTION = DecimalNode.valueOf(new BigDecimal("1.5"));
    private static final Map<Class<?>, JsonNode> FIXED = fixedValues();
    private static final Map<Class<?>, Object> WRITTEN_AS_THE_MAPPER_WRITES = examples();

    private SimpleValues() {
    }

    private static Map<Class<?>, JsonNode> fixedValues() {
        final Map<Class<?>, JsonNode> fixed = new HashMap<>();
        for (final Class<?> type : Arrays.asList(int.class, long.class, short.class, byte.class, Integer.class,
                Long.class, Short.class, Byte.class, BigInteger.class)) {
            fixed.put(type, WHOLE);
        }
        for (final Class<?> type : Arrays.asList(double.class, float.class, Double.class, Float.class,
                BigDecimal.class)) {
            fixed.put(type, FRACTION);
        }
        fixed.put(boolean.class, BooleanNode.TRUE);
        fixed.put(Boolean.class, BooleanNode.TRUE);
        fixed.put(char.class, TextNode.valueOf("a"));
        fixed.put(Character.class, TextNode.valueOf("a"));
        return fixed;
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
    static JsonNode of(final ObjectMapper mapper, final Class<?> type, final String name) {
        if (CharSequence.class.isAssignableFrom(type)) {
            return TextNode.valueOf(name);
        }
        final JsonNode fixed = FIXED.get(type);
        if (fixed != null) {
            return fixed;
        }
        return type.isEnum() ? firstConstant(mapper, type) : example(mapper, type);
    }

    private static JsonNode firstConstant(final ObjectMapper mapper, final Class<?> type) {
        final Object[] constants = type.getEnumConstants();
        return constants.length == 0 ? null : written(mapper, constants[0]);
    }

    private static JsonNode example(final ObjectMapper mapper, final Class<?> type) {
        final Object example = WRITTEN_AS_THE_MAPPER_WRITES.get(type);
        return example == null ? otherNumber(type) : written(mapper, example);
    }

    // A number of another kind, such as an AtomicLong, as a fraction Jackson reads into most
    private static JsonNode otherNumber(final Class<?> type) {
        return Number.class.isAssignableFrom(type) ? FRACTION : null;
    }

    // As the mapper writes it, or as text if it can't, as with java.time without its module
    private static JsonNode written(final ObjectMapper mapper, final Object value) {
        try {
            return mapper.valueToTree(value);
        } catch (IllegalArgumentException unwritable) {
            return TextNode.valueOf(String.valueOf(value));
        }
    }
}
