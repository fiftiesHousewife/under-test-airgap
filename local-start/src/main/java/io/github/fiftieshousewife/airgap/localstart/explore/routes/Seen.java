package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

// The values the application has shown under each name, a few each, in a JSON response or the fields of the routes a
// page names.
final class Seen {

    private static final int MOST = 5;
    private final Map<String, Set<String>> shown = new HashMap<>();

    void offer(final String name, final String value) {
        final Set<String> values = shown.computeIfAbsent(key(name), each -> new LinkedHashSet<>());
        if (!Templates.value(value).isEmpty() && values.size() < MOST) {
            values.add(value);
        }
    }

    // The values shown under any of the names
    Set<String> under(final Collection<String> names) {
        final Set<String> values = new LinkedHashSet<>();
        names.forEach(name -> values.addAll(shown.getOrDefault(key(name), new LinkedHashSet<>())));
        return values;
    }

    private static String key(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
