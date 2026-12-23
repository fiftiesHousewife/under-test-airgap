package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// The agent's table of the comparisons and methods in the application's classes, by number, and each outcome line read
// with the place and the call it names: the place as class.method:line#comparison, the call as
// class.method(descriptor)#call
final class PlacesTable {

    private final Map<Integer, Map<?, ?>> places = new HashMap<>();
    private final Map<Integer, String> methods = new HashMap<>();

    void add(final String lines) {
        for (final String line : lines.split("\n")) {
            if (!line.isEmpty()) {
                kept((Map<?, ?>) JsonText.parse(line));
            }
        }
    }

    private void kept(final Map<?, ?> line) {
        if (line.containsKey("place")) {
            places.put(number(line.get("place")), line);
        } else if (line.containsKey("method")) {
            methods.put(number(line.get("method")), String.format(Locale.ROOT, "%s%s", line.get("name"),
                    line.get("descriptor")));
        }
    }

    Comparison comparison(final List<?> outcome) {
        final Map<?, ?> place = places.getOrDefault(number(outcome.get(0)), Collections.emptyMap());
        final String at = text(place.get("at"));
        final Outcome result = new Outcome(at, text(place.get("relation")), text(outcome.get(3)))
                .withPlace(at == null ? null : String.format(Locale.ROOT, "%s#%d", at, number(place.get("comparison"))))
                .withSite(site(number(outcome.get(1)), number(outcome.get(2))));
        return new Comparison(text(place.get("kind")), text(place.get("read")), texts(outcome, 4), texts(outcome, 5),
                result);
    }

    // The call as class.method(descriptor)#call, null where none of the application's code made it
    private String site(final int method, final int call) {
        final String name = methods.get(method);
        return name == null ? null : String.format(Locale.ROOT, "%s#%d", name, call);
    }

    private static int number(final Object value) {
        return value instanceof Number ? ((Number) value).intValue() : -1;
    }

    private static String text(final Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static List<String> texts(final List<?> outcome, final int at) {
        return outcome.size() > at && outcome.get(at) instanceof List
                ? ((List<?>) outcome.get(at)).stream().map(PlacesTable::text).collect(Collectors.toList())
                : Collections.emptyList();
    }
}
