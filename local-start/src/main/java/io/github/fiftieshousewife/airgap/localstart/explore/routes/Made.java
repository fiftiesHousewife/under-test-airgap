package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The ids the application gave in a 2xx response to a POST, which made something, each under its resource's name (see
// AnsweredValues): POST /users responding with resourceId 4 made userId 4. A request that destroys may name in its
// path only an id made under the name of its own parameter, so the explorer deletes, removes or locks only what it
// made itself, never a row that was there before, such as the user whose login it sends in a header, nor a row whose
// id a response gave in passing, as an office's officeId 1 in the response that made a client.
final class Made {

    private static final String NOTHING = "airgap";
    private final Map<String, Set<String>> ids = new HashMap<>();

    void record(final Route route, final Page page) {
        if ("POST".equals(route.getMethod()) && page.getStatus() / 100 == 2) {
            AnsweredValues.idsOf(page).forEach(value -> ids.computeIfAbsent(key(value.getKey()),
                    name -> new HashSet<>()).add(value.getValue()));
        }
    }

    // Those of the candidates the explorer made under the field's name; with none, a made-up value that names nothing
    List<String> only(final String field, final List<String> candidates) {
        final Set<String> made = ids.getOrDefault(key(field), Collections.emptySet());
        final List<String> named = candidates.stream().filter(made::contains).collect(Collectors.toList());
        return named.isEmpty() ? Collections.singletonList(NOTHING) : named;
    }

    // Whether the explorer made the value under the field's name
    boolean has(final String field, final String value) {
        return ids.getOrDefault(key(field), Collections.emptySet()).contains(value);
    }

    // Whether the route destroys or sets a password, as an API operation, so its path's values must name what the
    // explorer made
    static boolean limits(final Route route, final String name) {
        return route.getOperation() != null && route.getOperation().isInPath(name)
                && (Words.destroys(route) || Words.setsAPassword(route));
    }

    private static String key(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
