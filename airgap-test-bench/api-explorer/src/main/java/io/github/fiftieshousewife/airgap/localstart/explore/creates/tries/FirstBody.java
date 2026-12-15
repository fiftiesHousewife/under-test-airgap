package io.github.fiftieshousewife.airgap.localstart.explore.creates.tries;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed.AllowedValues;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import io.github.fiftieshousewife.airgap.localstart.types.JavaTypes;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;

/** A create's first try (see {@link FirstBodies}): each field its example, the run's date as written, or its marker. */
public final class FirstBody {

    private static final Map<String, String> PLAIN_BY_TYPE = plainsByType();
    private final Map<String, String> sent = new LinkedHashMap<>();
    private final Map<String, String> marked = new LinkedHashMap<>();
    private final Map<String, String> given = new LinkedHashMap<>();

    private final BiFunction<String, String, Optional<String>> freshMarkers;
    private final LocalDate today;
    private final Map<String, AllowedValues> allowed;
    private final Set<String> runDated = new HashSet<>();

    FirstBody(final BiFunction<String, String, Optional<String>> fresh, final LocalDate today,
            final Map<String, AllowedValues> allowed) {
        this.freshMarkers = fresh;
        this.today = today;
        this.allowed = new HashMap<>(allowed);
    }

    // A plain value of the field's type: for a number, 1, where codes and an enum's numbers most often start; for text,
    // the run's date written in the date pattern the body holds, if it holds one, else as ISO, as a text field with no
    // example most often holds a date
    Optional<String> plain(final String field) {
        final String type = allowedOf(field).getType();
        if ("integer".equals(type) || "number".equals(type)) {
            return Optional.of("1");
        }
        if (!"string".equals(type)) {
            return Optional.empty();
        }
        final Map<String, String> dated = new LinkedHashMap<>(sent);
        dated.put(field, today.toString());
        SentDates.inSentPattern(dated);
        return Optional.of(dated.get(field));
    }

    // An example of a type the document gives none for: true, none for text, {} or [], a format's plain value, else 1
    static String plainOfType(final String type) {
        return PLAIN_BY_TYPE.containsKey(type) ? PLAIN_BY_TYPE.get(type) : JavaTypes.plainOf(type).orElse("1");
    }

    private static Map<String, String> plainsByType() {
        final Map<String, String> plains = new HashMap<>();
        plains.put("boolean", "true");
        plains.put("string", null);
        plains.put("object", "{}");
        plains.put("array", "[]");
        return plains;
    }

    AllowedValues allowedOf(final String field) {
        return allowed.getOrDefault(field, AllowedValues.any(null));
    }

    // A new marker for the field, none of the run's markers and none of an earlier run's
    Optional<String> fresh(final String field) {
        return freshMarkers.apply(field, allowedOf(field).getType());
    }

    // A new marker for the field that is a whole number, for a field the application parses as one
    Optional<String> freshNumber(final String field) {
        return freshMarkers.apply(field, "integer");
    }

    // The body, each value that is a marker, its first or one held (see HeldMarkers), or that broke a unique key,
    // replaced by a fresh one, so a body that made a row makes another whose unique values don't clash with the first's
    Map<String, String> freshFor(final Map<String, String> body, final HeldMarkers held,
            final Collection<String> clashing) {
        final Map<String, String> fresh = new LinkedHashMap<>(body);
        body.forEach((field, value) -> {
            if (!held.holding(value).isEmpty() || value.equals(marked.get(field)) || clashing.contains(value)) {
                fresh(field).ifPresent(marker -> fresh.put(field, marker));
            }
        });
        return fresh;
    }

    Map<String, String> values() {
        return Collections.unmodifiableMap(sent);
    }

    Map<String, String> markers() {
        return Collections.unmodifiableMap(marked);
    }

    Map<String, String> examples() {
        return Collections.unmodifiableMap(given);
    }

    void marker(final String field, final String marker) {
        sent.put(field, marker);
        marked.put(field, marker);
    }

    void example(final String field, final String example) {
        sent.put(field, example);
        given.put(field, example);
    }

    // Each date written in the date pattern the body holds, if any, as an application taking a pattern reads each so
    void inSentPattern(final Set<String> kept) {
        SentDates.inSentPattern(sent, kept);
    }

    // The run's date, written in the pattern of the field's example
    void dated(final String field, final LocalDate today, final String pattern) {
        sent.put(field, SentDates.rewritten(today.toString(), pattern));
        runDated.add(field);
    }

    Set<String> datedFields() {
        return Collections.unmodifiableSet(runDated);
    }

    // Whether a value sent is the run's date, in whatever pattern it is written
    boolean isRunDate(final String value) {
        return value != null && SentDates.patternOf(value)
                .map(pattern -> SentDates.rewritten(today.toString(), pattern).equals(value)).orElse(false);
    }

    LocalDate runDate() {
        return today;
    }

    // A week after the run's date, written as the date sent is, for a date that must be later: later than another date
    // sent the run's date, yet within the month or so an application allows a date to be ahead
    Optional<String> later(final String sentDate) {
        return SentDates.patternOf(sentDate).map(pattern -> SentDates.rewritten(today.plusWeeks(1).toString(),
                pattern));
    }
}
