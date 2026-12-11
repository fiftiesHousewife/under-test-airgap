package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * A create's first try (see {@link FirstBodies}): each field its example, the run's date written as its example, or
 * its marker.
 */
public final class FirstBody {

    private final Map<String, String> sent = new LinkedHashMap<>();
    private final Map<String, String> marked = new LinkedHashMap<>();
    private final Map<String, String> given = new LinkedHashMap<>();

    private final Function<String, Optional<String>> freshMarkers;
    private final LocalDate today;
    private final Set<String> textFields;

    FirstBody(final Function<String, Optional<String>> fresh, final LocalDate today, final Set<String> textFields) {
        this.freshMarkers = fresh;
        this.today = today;
        this.textFields = new HashSet<>(textFields);
    }

    // For a text field, the run's date written in the date pattern the body holds, if it holds one, else as ISO
    Optional<String> date(final String field) {
        if (!textFields.contains(field)) {
            return Optional.empty();
        }
        final Map<String, String> dated = new LinkedHashMap<>(sent);
        dated.put(field, today.toString());
        SentDates.inSentPattern(dated);
        return Optional.of(dated.get(field));
    }

    // A new marker for the field, none of the run's markers and none of an earlier run's
    Optional<String> fresh(final String field) {
        return freshMarkers.apply(field);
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

    // Each date written in the date pattern the body holds, if it holds one, as an application taking a pattern reads
    // every date by it
    void inSentPattern() {
        SentDates.inSentPattern(sent);
    }

    // The run's date, written in the pattern of the field's example
    void dated(final String field, final LocalDate today, final String pattern) {
        sent.put(field, SentDates.rewritten(today.toString(), pattern));
    }
}
