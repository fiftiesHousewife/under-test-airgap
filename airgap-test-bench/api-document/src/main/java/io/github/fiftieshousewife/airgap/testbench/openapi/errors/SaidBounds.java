package io.github.fiftieshousewife.airgap.testbench.openapi.errors;

import java.math.BigDecimal;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The bounds a message says, as JSON Schema's keywords. Every saying is read, so "greater than 0 and less than or
// equal to 100" gives both sides, but text one saying took isn't read again: "not be greater than 100" is a maximum,
// not also an exclusive minimum. A number runs to its end, so a date or an exponent gives none. A count of characters
// or items is a length: "size must be between 1 and 50" gives minLength and maxLength
final class SaidBounds {

    private static final String NUMBER = "(-?\\d{1,18}(?:\\.\\d{1,18})?)(?![\\d.:/-]*\\d|[eE][+-]?\\d)";
    private static final String NEGATED = "(?:cannot|can't|can not|not|no)(?: be)? ";
    private static final Pattern CHARACTERS = Pattern.compile("\\b(?:size|length|characters?|chars|digits)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ITEMS = Pattern.compile("\\b(?:items|elements|entries)\\b", Pattern.CASE_INSENSITIVE);
    private static final Map<Pattern, String[]> SAYINGS = new LinkedHashMap<>();

    static {
        saying("(?:less|lower) than the maximum value " + NUMBER, "exclusiveMaximum");
        saying("greater than the minimum value " + NUMBER, "exclusiveMinimum");
        saying("between " + NUMBER + " and " + NUMBER, "minimum", "maximum");
        saying("(?:minimum value|minimum of|minimum is|at least|greater than or equal to|" + NEGATED + "less than) "
                + NUMBER, "minimum");
        saying("(?:maximum value|maximum of|maximum is|at most|less than or equal to|" + NEGATED
                + "(?:greater|more) than) " + NUMBER, "maximum");
        saying("(?:greater|more) than " + NUMBER, "exclusiveMinimum");
        saying("(?:less|fewer) than " + NUMBER, "exclusiveMaximum");
    }

    private final Map<String, String> found = new LinkedHashMap<>();
    private final BitSet taken = new BitSet();

    private SaidBounds() {
    }

    private static void saying(final String saying, final String... keywords) {
        SAYINGS.put(Pattern.compile(saying, Pattern.CASE_INSENSITIVE), keywords);
    }

    static Map<String, String> of(final String text) {
        final SaidBounds reading = new SaidBounds();
        SAYINGS.forEach((saying, keywords) -> reading.read(saying.matcher(text), keywords));
        final String counted = counted(text);
        return counted.isEmpty() ? reading.found : asCounts(reading.found, counted);
    }

    private void read(final Matcher said, final String[] keywords) {
        while (said.find()) {
            if (taken.get(said.start(), said.end()).isEmpty()) {
                taken.set(said.start(), said.end());
                put(said, keywords);
            }
        }
    }

    private void put(final Matcher said, final String[] keywords) {
        for (int at = 0; at < keywords.length; at++) {
            found.putIfAbsent(keywords[at], said.group(at + 1));
        }
    }

    // What the message counts, as the end of a JSON Schema keyword: Items, Length, or nothing for a number
    private static String counted(final String text) {
        if (ITEMS.matcher(text).find()) {
            return "Items";
        }
        return CHARACTERS.matcher(text).find() ? "Length" : "";
    }

    // A count's bounds: "more than 8 characters" is a minLength of 9; a count that isn't whole bounds nothing
    private static Map<String, String> asCounts(final Map<String, String> found, final String counted) {
        final Map<String, String> counts = new LinkedHashMap<>();
        found.forEach((keyword, value) -> count(keyword, value)
                .ifPresent(count -> counts.put((isLower(keyword) ? "min" : "max") + counted, count)));
        return counts;
    }

    private static Optional<String> count(final String keyword, final String value) {
        final BigDecimal shift = keyword.startsWith("exclusive") ? BigDecimal.ONE : BigDecimal.ZERO;
        final BigDecimal count = new BigDecimal(value).add(isLower(keyword) ? shift : shift.negate());
        return count.stripTrailingZeros().scale() <= 0 ? Optional.of(count.toBigInteger().toString())
                : Optional.empty();
    }

    private static boolean isLower(final String keyword) {
        return keyword.endsWith("inimum");
    }
}
