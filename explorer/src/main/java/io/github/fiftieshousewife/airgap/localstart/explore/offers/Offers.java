package io.github.fiftieshousewife.airgap.localstart.explore.offers;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The values responses offered each field of each route, in the order offered, by the route's key. */
public final class Offers {

    private final Map<String, Set<String>> offered = new HashMap<>();

    /**
     * Keeps the values a response offered.
     *
     * @param now the values it offered, by field
     * @return the fields offered a value not offered them before
     */
    public Set<String> offer(final String route, final Map<String, ? extends Collection<String>> now) {
        final Set<String> newly = new LinkedHashSet<>();
        now.forEach((name, values) -> {
            if (offered.computeIfAbsent(key(route, name), ignoredEach -> new LinkedHashSet<>()).addAll(values)) {
                newly.add(name);
            }
        });
        return newly;
    }

    /** @return the values responses offered the field, in the order offered */
    public Set<String> to(final String route, final String field) {
        return offered.getOrDefault(key(route, field), new LinkedHashSet<>());
    }

    private static String key(final String route, final String name) {
        return route + " " + name.toLowerCase(Locale.ROOT);
    }
}
