package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

// The ids the application gave in a 2xx response to a POST, which made something, each under its resource's name (see
// AnsweredValues), POST /users responding with id 4 making userId 4, and under the collection the POST was sent to,
// /users. A part of a path after a collection, /users/{x}, is offered the ids made there first, newest first, whatever
// its parameter is named. A request that destroys may name in its path only an id the explorer made, so it deletes,
// removes or locks only what it made itself, not a row that was there before, such as the user whose login it sends in
// a header, nor a row whose id a response gave in passing, as a store's storeId 1 in the response that made an order.
// A row it deleted is offered no more, nor are those made under it, and a row the application wouldn't delete isn't
// named by that route again. An id made under a parent's id, a charge in /loans/11/charges, is sent with that parent.
final class Made {

    private static final String NOTHING = "airgap";
    private final Map<String, Set<String>> ids = new HashMap<>();
    private final Map<String, Set<String>> inCollections = new HashMap<>();
    private final Map<String, Set<String>> rejected = new HashMap<>();
    private final Map<String, Map<String, String>> parents = new HashMap<>();
    private Map<String, String> lastSent = Collections.emptyMap();

    // The ids a POST's 2xx made, kept; none for any other response
    List<String> record(final Route route, final Page page, final Set<String> generated) {
        final List<String> made = new ArrayList<>();
        if ("POST".equals(route.getMethod()) && page.getStatus() / 100 == 2) {
            final String collection = Urls.shown(route.getUrl().getPath());
            AnsweredValues.idsOf(page, generated).forEach(id -> {
                newest(ids.computeIfAbsent(key(id.getKey()), ignoredName -> new LinkedHashSet<>()), id.getValue());
                newest(inCollections.computeIfAbsent(collection, ignoredPath -> new LinkedHashSet<>()), id.getValue());
                parents.put(collection + "\n" + id.getValue(), inPath(collection, lastSent));
                made.add(id.getValue());
            });
        }
        return made;
    }

    private static void newest(final Set<String> made, final String id) {
        made.remove(id);
        made.add(id);
    }

    // A response to a route that destroys, for each id its path named: a 2xx removed the row, so no route is offered
    // it again; a 4xx shows the application doesn't remove it, as for a row another refers to, so the route names the
    // next row made. How many ids it struck
    int answered(final Route route, final Page page, final Map<String, String> sent) {
        lastSent = new HashMap<>(sent);
        final int kind = page.getStatus() / 100;
        return sent.entrySet().stream().filter(named -> limits(route, named.getKey()))
                .mapToInt(named -> kind == 2 ? forget(route, named.getKey(), named.getValue())
                        : reject(route, named.getValue(), kind == 4))
                .sum();
    }

    private int reject(final Route route, final String id, final boolean rejecting) {
        return rejecting && rejected.computeIfAbsent(route.key(), ignoredKey -> new HashSet<>()).add(id) ? 1 : 0;
    }

    private int forget(final Route route, final String field, final String id) {
        final boolean named = ids.getOrDefault(key(field), Collections.emptySet()).remove(id);
        final boolean collected = inCollections.getOrDefault(collectionOf(route, field), new HashSet<>()).remove(id);
        inCollections.forEach((collection, made) -> made.removeIf(child -> id.equals(parents
                .getOrDefault(collection + "\n" + child, Collections.emptyMap()).get(field))));
        return named || collected ? 1 : 0;
    }

    // The ids made in the collection the path names before the field, newest first; none if the field isn't in the
    // path
    List<String> inCollection(final Route route, final String field) {
        final List<String> made = new ArrayList<>(inCollections.getOrDefault(collectionOf(route, field),
                Collections.emptySet()));
        Collections.reverse(made);
        return made;
    }

    // The path before the field's part, or empty if the field isn't in the path
    private static String collectionOf(final Route route, final String field) {
        final String path = Urls.shown(route.getUrl().getPath());
        final int at = path.indexOf("/{" + field + "}");
        return at < 0 ? "" : path.substring(0, at);
    }

    // The ids made in the field's collection, then those of the candidates made under its name; with none, a made-up
    // value that names nothing
    List<String> only(final Route route, final String field, final List<String> candidates) {
        final Set<String> named = new LinkedHashSet<>(inCollection(route, field));
        named.addAll(candidates.stream().filter(value -> isNamed(field, value)).collect(Collectors.toList()));
        named.removeAll(rejected.getOrDefault(route.key(), Collections.emptySet()));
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

    // The values, each path part before an id made under a parent set to the parent's, unless it is the one changed
    Map<String, String> withParents(final Route route, final Map<String, String> values, final String changed) {
        values.entrySet().stream().filter(each -> FieldNames.isInPath(route, each.getKey()))
                .map(each -> parents.get(collectionOf(route, each.getKey()) + "\n" + each.getValue()))
                .filter(Objects::nonNull).flatMap(made -> made.entrySet().stream())
                .filter(parent -> values.containsKey(parent.getKey()) && !parent.getKey().equals(changed))
                .collect(Collectors.toList()).forEach(parent -> values.put(parent.getKey(), parent.getValue()));
        return values;
    }

    // The values sent to the parts of the collection's path
    private static Map<String, String> inPath(final String collection, final Map<String, String> sent) {
        return sent.entrySet().stream().filter(each -> collection.contains("{" + each.getKey() + "}"))
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
