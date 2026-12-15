package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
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
    private final Set<String> givenAsNumbers = new HashSet<>();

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

    // A response's values by name, and those it gave as JSON numbers (see AnsweredValues#numbersIn)
    void answered(final List<Map.Entry<String, String>> values, final List<Map.Entry<String, String>> numbers) {
        values.forEach(each -> offer(each.getKey(), each.getValue()));
        numbers.forEach(each -> givenAsNumbers.add(key(each.getKey()) + "=" + each.getValue()));
    }

    // The values shown under any of the names for a field of the type: for text, only those shown as text, as a time
    // a response gave as a number of milliseconds is no date written out
    Set<String> under(final Collection<String> names, final String type) {
        if (!"string".equals(type)) {
            return under(names);
        }
        final Set<String> values = new LinkedHashSet<>();
        names.forEach(name -> shown.getOrDefault(key(name), Collections.emptySet()).stream()
                .filter(value -> !givenAsNumbers.contains(key(name) + "=" + value)).forEach(values::add));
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
