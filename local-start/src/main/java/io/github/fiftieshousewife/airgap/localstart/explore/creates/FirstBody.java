package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A create's first try (see {@link FirstBodies}): each field its example, the run's date written as its example, or
 * its marker.
 */
public final class FirstBody {

    private final Map<String, String> sent = new LinkedHashMap<>();
    private final Map<String, String> marked = new LinkedHashMap<>();
    private final Map<String, String> given = new LinkedHashMap<>();

    FirstBody() {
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

    // The run's date, written in the pattern of the field's example
    void dated(final String field, final LocalDate today, final String pattern) {
        sent.put(field, SentDates.rewritten(today.toString(), pattern));
    }
}
