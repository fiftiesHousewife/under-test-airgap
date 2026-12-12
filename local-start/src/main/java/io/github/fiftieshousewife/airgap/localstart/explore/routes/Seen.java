package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

// The values the application has shown under each name, a few each, in a JSON response or the fields of the routes a
// page names. A value made only of asterisks is one the application hid, as Spring Boot's actuator shows a secret
// setting, ******, and is never offered.
final class Seen {

    private static final int MOST = 5;
    private static final Pattern HIDDEN = Pattern.compile("\\*{3,}");
    private final Map<String, Set<String>> shown = new HashMap<>();

    void offer(final String name, final String value) {
        final Set<String> values = shown.computeIfAbsent(key(name), ignoredEach -> new LinkedHashSet<>());
        if (!Templates.value(value).isEmpty() && !HIDDEN.matcher(value).matches() && values.size() < MOST) {
            values.add(value);
        }
    }

    // The values shown under any of the names
    Set<String> under(final Collection<String> names) {
        final Set<String> values = new LinkedHashSet<>();
        names.forEach(name -> values.addAll(shown.getOrDefault(key(name), new LinkedHashSet<>())));
        return values;
    }

    // A path part's values: those given so far, else those shown under a name like it, else its page's own
    Set<String> inPath(final Set<String> values, final String field, final String given) {
        values.addAll(under(FieldNames.alike(field)));
        if (values.isEmpty()) {
            values.add(given.isEmpty() ? FieldNames.FILLERS.get(1) : given);
        }
        return values;
    }

    private static String key(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
