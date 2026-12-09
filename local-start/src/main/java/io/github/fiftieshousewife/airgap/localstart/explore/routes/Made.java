package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// The ids the application gave in a 2xx response to a POST, which made something, each under its resource's name (see
// AnsweredValues), POST /users responding with id 4 making userId 4, and under the collection the POST was sent to,
// /users. A part of a path after a collection, /users/{x}, is offered the ids made there first, newest first, whatever
// its parameter is named. A request that destroys may name in its path only an id the explorer made, so it deletes,
// removes or locks only what it made itself, not a row that was there before, such as the user whose login it sends in
// a header, nor a row whose id a response gave in passing, as a store's storeId 1 in the response that made an order.
final class Made {

    private static final String NOTHING = "airgap";
    private final Map<String, Set<String>> ids = new HashMap<>();
    private final Map<String, Set<String>> inCollections = new HashMap<>();

    void record(final Route route, final Page page, final Set<String> generated) {
        if ("POST".equals(route.getMethod()) && page.getStatus() / 100 == 2) {
            final String collection = Urls.shown(route.getUrl().getPath());
            AnsweredValues.idsOf(page, generated).forEach(id -> {
                newest(ids.computeIfAbsent(key(id.getKey()), name -> new LinkedHashSet<>()), id.getValue());
                newest(inCollections.computeIfAbsent(collection, path -> new LinkedHashSet<>()), id.getValue());
            });
        }
    }

    private static void newest(final Set<String> made, final String id) {
        made.remove(id);
        made.add(id);
    }

    // The ids made in the collection the path names before the field, newest first; none if the field isn't in the
    // path
    List<String> inCollection(final Route route, final String field) {
        final String path = Urls.shown(route.getUrl().getPath());
        final int at = path.indexOf("/{" + field + "}");
        final List<String> made = at < 0 ? new ArrayList<>()
                : new ArrayList<>(inCollections.getOrDefault(path.substring(0, at), Collections.emptySet()));
        Collections.reverse(made);
        return made;
    }

    // The ids made in the field's collection, then those of the candidates made under its name; with none, a made-up
    // value that names nothing
    List<String> only(final Route route, final String field, final List<String> candidates) {
        final Set<String> named = new LinkedHashSet<>(inCollection(route, field));
        named.addAll(candidates.stream().filter(value -> isNamed(field, value)).collect(Collectors.toList()));
        return named.isEmpty() ? Collections.singletonList(NOTHING) : new ArrayList<>(named);
    }

    // Whether the explorer made the value, in the field's collection or under its name
    boolean has(final Route route, final String field, final String value) {
        return isNamed(field, value) || inCollection(route, field).contains(value);
    }

    private boolean isNamed(final String field, final String value) {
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
