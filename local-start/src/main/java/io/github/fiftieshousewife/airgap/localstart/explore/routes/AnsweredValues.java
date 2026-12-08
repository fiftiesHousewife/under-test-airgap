package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.web.PathWords;
import java.net.URL;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// The values a JSON response gives, by name: each short text or whole number under a key. An id, under id or
// resourceId, is given again under the name REST's habit gives a path's parameter for its resource: /clients
// responding with id 7 gives clientId 7 as well, which /clients/{clientId} takes ahead of any other resource's id.
final class AnsweredValues {

    private static final Pattern ANSWERED = Pattern.compile(
            "\"(\\w+)\"\\s*:\\s*(?:\"([^\"\\\\]{1,64})\"|(-?\\d{1,18})\\b)");
    private static final Set<String> IDS = new HashSet<>(Arrays.asList("id", "resourceid"));

    private AnsweredValues() {
    }

    static List<Map.Entry<String, String>> of(final Page page) {
        final List<Map.Entry<String, String>> values = new ArrayList<>();
        final String resource = resourceOf(page.getUrl());
        final Matcher value = ANSWERED.matcher(page.getBody());
        while (value.find()) {
            final String name = value.group(1);
            final String given = value.group(2) != null ? value.group(2) : value.group(3);
            values.add(new AbstractMap.SimpleImmutableEntry<>(name, given));
            if (!resource.isEmpty() && IDS.contains(name.toLowerCase(Locale.ROOT))) {
                values.add(new AbstractMap.SimpleImmutableEntry<>(resource + "Id", given));
            }
        }
        return values;
    }

    // Only the ids a response gives its own resource, under the resource's name: clientId for /clients
    static List<Map.Entry<String, String>> idsOf(final Page page) {
        final String name = resourceOf(page.getUrl()) + "Id";
        return of(page).stream().filter(value -> value.getKey().equals(name)).collect(Collectors.toList());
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
