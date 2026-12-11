package io.github.fiftieshousewife.airgap.localstart.explore.creates;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SentDates;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A create's first try (see {@link FirstBodies}): each text or number field its marker, each date field the run's
 * date, written as the field's example is.
 */
public final class FirstBody {

    private final Map<String, String> sent = new LinkedHashMap<>();
    private final Map<String, String> marked = new LinkedHashMap<>();

    FirstBody() {
    }

    Map<String, String> values() {
        return Collections.unmodifiableMap(sent);
    }

    Map<String, String> markers() {
        return Collections.unmodifiableMap(marked);
    }

    void add(final Field field, final Optional<String> datePattern, final List<String> made) {
        if (datePattern.isPresent()) {
            sent.put(field.getName(), datePattern.get());
        } else if (!made.isEmpty()) {
            sent.put(field.getName(), made.get(0));
            marked.put(field.getName(), made.get(0));
        }
    }

    // Each date field's pattern, held in the body until now, becomes the run's date in that pattern
    void dated(final LocalDate today) {
        sent.replaceAll((name, value) -> marked.containsKey(name) ? value
                : SentDates.rewritten(today.toString(), value));
    }
}
