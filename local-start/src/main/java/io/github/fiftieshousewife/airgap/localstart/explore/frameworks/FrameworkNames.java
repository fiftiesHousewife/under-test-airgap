package io.github.fiftieshousewife.airgap.localstart.explore.frameworks;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;

import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * The names a framework's own endpoint takes in its path, read from the response of the endpoint that lists them, by
 * the name of the path's variable: Spring Boot Actuator's caches, environment and configuration properties, under any
 * base path, and springdoc's groups of an API document. Each is found by a walk through the response's JSON: a key, *
 * for every value of an object or a list, ~ for an object's keys.
 */
public final class FrameworkNames {

    private static final int MOST = 3;
    private static final List<Listing> LISTINGS = Arrays.asList(
            new Listing("/caches", "cache", "cacheManagers", "*", "caches", "~"),
            new Listing("/env", "toMatch", "propertySources", "*", "properties", "~"),
            new Listing("/configprops", "prefix", "contexts", "*", "beans", "*", "prefix"),
            new Listing("/api-docs/swagger-config", "group", "urls", "*", "name"));

    private FrameworkNames() {
    }

    /**
     * @param path the path a response came from
     * @param body the response's body, JSON for a framework's listing
     * @return a few names it lists, each by the variable that takes it; none if no framework's listing is at the path
     */
    public static List<Map.Entry<String, String>> in(final String path, final String body) {
        final List<Map.Entry<String, String>> names = new ArrayList<>();
        for (final Listing listing : LISTINGS) {
            if (path.endsWith(listing.suffix)) {
                walk(parsed(body), listing.steps).stream().limit(MOST).forEach(name -> names.add(
                        new AbstractMap.SimpleImmutableEntry<>(listing.variable, name)));
            }
        }
        return names;
    }

    private static Object parsed(final String body) {
        try {
            return JsonText.parse(body);
        } catch (IllegalArgumentException notJson) {
            return null;
        }
    }

    // The names the steps reach from the node: the text at the end of each, or an object's keys for ~
    private static List<String> walk(final Object node, final List<String> steps) {
        if (steps.isEmpty()) {
            return node instanceof String ? Arrays.asList((String) node) : new ArrayList<>();
        }
        final String step = steps.get(0);
        if ("~".equals(step)) {
            return keysOf(node);
        }
        final List<String> found = new ArrayList<>();
        within(node, step).forEach(inner -> found.addAll(walk(inner, steps.subList(1, steps.size()))));
        return found;
    }

    private static List<String> keysOf(final Object node) {
        final List<String> keys = new ArrayList<>();
        if (node instanceof Map) {
            ((Map<?, ?>) node).keySet().forEach(key -> keys.add(String.valueOf(key)));
        }
        return keys;
    }

    // The values a step reaches: every value for *, else the value of the key
    private static Collection<?> within(final Object node, final String step) {
        if (node instanceof List) {
            return "*".equals(step) ? (List<?>) node : new ArrayList<>();
        }
        if (!(node instanceof Map)) {
            return new ArrayList<>();
        }
        final Map<?, ?> object = (Map<?, ?>) node;
        return "*".equals(step) ? object.values() : Arrays.asList(object.get(step));
    }

    private static final class Listing {

        private final String suffix;
        private final String variable;
        private final List<String> steps;

        Listing(final String suffix, final String variable, final String... steps) {
            this.suffix = suffix;
            this.variable = variable;
            this.steps = Arrays.asList(steps);
        }
    }
}
