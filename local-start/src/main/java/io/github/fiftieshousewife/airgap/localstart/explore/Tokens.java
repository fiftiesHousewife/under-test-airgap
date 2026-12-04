package io.github.fiftieshousewife.airgap.localstart.explore;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

// The hidden fields that are tokens an application issues afresh each time it shows a page, such as a CSRF token (one
// guarding against forged requests), told from one that names a row, such as an id: the same page, shown again at the
// same address, gives a token's field other values, each long and not a number, as a row's version is. A token is sent
// with the latest value any page gave it, as the application checks it against the last it issued; any other hidden
// field keeps its form's own.
final class Tokens {

    private static final Pattern LOOKS_ISSUED = Pattern.compile("(?=.*\\D)\\S{8,}");

    private final Map<String, Set<String>> lastShown = new HashMap<>();
    private final Map<String, String> latestByName = new HashMap<>();

    // Keeps the hidden values of the forms a page shown at this address gives
    void shown(final String address, final List<Route> named) {
        hiddenIn(named).forEach((name, values) -> {
            final Set<String> before = lastShown.put(address + " " + name, values);
            if (before != null && !before.equals(values) || latestByName.containsKey(name)) {
                values.forEach(value -> latestByName.put(name, value));
            }
        });
    }

    // The values that look issued which the routes' hidden fields have, by name
    private static Map<String, Set<String>> hiddenIn(final List<Route> named) {
        final Map<String, Set<String>> hidden = new HashMap<>();
        named.forEach(route -> route.getFields().forEach((name, given) -> {
            if (route.isHidden(name) && LOOKS_ISSUED.matcher(given).matches()) {
                hidden.computeIfAbsent(name, each -> new LinkedHashSet<>()).add(given);
            }
        }));
        return hidden;
    }

    // The latest value of a token by this name, if one is
    Optional<String> latest(final String name) {
        return Optional.ofNullable(latestByName.get(name));
    }
}
