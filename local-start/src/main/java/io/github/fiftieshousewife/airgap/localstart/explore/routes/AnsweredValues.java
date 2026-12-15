package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.explore.frameworks.FrameworkNames;
import io.github.fiftieshousewife.airgap.localstart.web.PathWords;
import java.net.URL;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The values a JSON response gives, by name: each short text or whole number under a key. An id is given again under
// the name REST's habit gives a path's parameter for its resource: /clients responding with id 7 gives clientId 7 as
// well, which /clients/{clientId} takes ahead of any other resource's id. An id is a value under any key that holds a
// key the request's insert generated (see SqlFacts); with none generated, the value under id.
final class AnsweredValues {

    private static final Pattern ANSWERED = Pattern.compile(
            "\"(\\w+)\"\\s*:\\s*(?:\"([^\"\\\\]{1,64})\"|(-?\\d{1,18})\\b)");

    private AnsweredValues() {
    }

    static List<Map.Entry<String, String>> of(final Page page, final Set<String> generated) {
        final List<Map.Entry<String, String>> values = new ArrayList<>();
        final String resource = resourceOf(page.getUrl());
        final String made = madeIn(page.getBody(), generated);
        final Matcher value = ANSWERED.matcher(page.getBody());
        while (value.find()) {
            final String name = value.group(1);
            final String given = valueOf(value);
            values.add(new AbstractMap.SimpleImmutableEntry<>(name, given));
            if (!resource.isEmpty() && isAnId(name, given, made)) {
                values.add(new AbstractMap.SimpleImmutableEntry<>(resource + "Id", given));
            }
        }
        values.addAll(FrameworkNames.in(page.getUrl().getPath(), page.getBody()));
        return values;
    }

    // Each name and value a JSON response gives as a number, not as text
    static List<Map.Entry<String, String>> numbersIn(final Page page) {
        final List<Map.Entry<String, String>> numbers = new ArrayList<>();
        final Matcher value = ANSWERED.matcher(page.getBody());
        while (value.find()) {
            if (value.group(3) != null) {
                numbers.add(new AbstractMap.SimpleImmutableEntry<>(value.group(1), value.group(3)));
            }
        }
        return numbers;
    }

    // Only the ids a response gives its own resource, under the resource's name for it, with each value: clientId for
    // /clients
    static List<Map.Entry<String, String>> idsOf(final Page page, final Set<String> generated) {
        final String name = resourceOf(page.getUrl()) + "Id";
        final List<Map.Entry<String, String>> ids = new ArrayList<>();
        final String made = madeIn(page.getBody(), generated);
        final Matcher value = ANSWERED.matcher(page.getBody());
        while (value.find()) {
            if (!"Id".equals(name) && (value.group(1).equals(name) || isAnId(value.group(1), valueOf(value),
                    made))) {
                ids.add(new AbstractMap.SimpleImmutableEntry<>(name, valueOf(value)));
            }
        }
        return ids;
    }

    // Whether the value is the id the request made (see madeIn), or, with no key generated, the value under id
    private static boolean isAnId(final String key, final String value, final String made) {
        return made == null ? "id".equals(key) : value.equals(made);
    }

    // The key the request's inserts generated that the response holds as its id: the one under id, else the only
    // generated value the response holds; none if it holds several, as an order's storeId may equal a key generated
    // for a line in another table; null with no key generated
    private static String madeIn(final String body, final Set<String> generated) {
        if (generated.isEmpty()) {
            return null;
        }
        final Map<String, String> held = generatedHeld(body, generated);
        final Set<String> values = new HashSet<>(held.values());
        return held.containsKey("id") ? held.get("id") : values.size() == 1 ? values.iterator().next() : "";
    }

    private static Map<String, String> generatedHeld(final String body, final Set<String> generated) {
        final Map<String, String> held = new LinkedHashMap<>();
        final Matcher value = ANSWERED.matcher(body);
        while (value.find()) {
            if (generated.contains(valueOf(value))) {
                held.putIfAbsent(value.group(1), valueOf(value));
            }
        }
        return held;
    }

    private static String valueOf(final Matcher value) {
        return value.group(2) != null ? value.group(2) : value.group(3);
    }

    // The resource a path names, singular: its last part that isn't a number, clients giving client; or none
    private static String resourceOf(final URL url) {
        final String[] parts = url.getPath().split("/");
        for (int at = parts.length - 1; at >= 0; at--) {
            if (!parts[at].isEmpty() && !Character.isDigit(parts[at].charAt(0))) {
                return PathWords.singular(parts[at]);
            }
        }
        return "";
    }
}
