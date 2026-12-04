package io.github.fiftieshousewife.airgap.localstart.explore;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

// The hidden fields that are tokens an application issues afresh each time it shows a page, such as a CSRF token (one
// guarding against forged requests), told from one that names a row, such as an id or a version. A token's value is
// long, of letters, digits and a few signs, and neither a number nor a UUID; and either the same page, shown again at
// the same address, gives the field another value, or two pages each give one value to all their forms' fields of that
// name, and not the same one, where rows' ids differ within a page. A token is sent with the latest value any page gave
// it, as the application checks it against the last it issued, or, if the application keeps it in a cookie of the
// field's name too (Openfire's csrf, Django's csrftoken), the cookie's, which a page may renew without showing it in a
// form; any other hidden field keeps its form's own. A field never seen hidden, such as a login's user, is never given
// a cookie's value.
final class Tokens {

    private static final Pattern LOOKS_ISSUED = Pattern.compile("(?=.*\\D)(?![0-9a-fA-F]{8}-[0-9a-fA-F]{4}-)"
            + "[A-Za-z0-9_+=.-]{8,}");

    private final Map<String, Set<String>> lastShown = new HashMap<>();
    private final Map<String, String> latestByName = new HashMap<>();
    private final Map<String, String> onePerPage = new HashMap<>();
    private final Set<String> found = new HashSet<>();
    private final Set<String> hiddenNames = new HashSet<>();
    private final Function<String, Optional<String>> cookies;

    Tokens(final Function<String, Optional<String>> cookies) {
        this.cookies = cookies;
    }

    // Keeps the hidden values of the forms a page shown at this address gives
    void shown(final String address, final List<Route> named) {
        named.forEach(route -> route.getFields().keySet().stream().filter(route::isHidden).forEach(hiddenNames::add));
        hiddenIn(named).forEach((name, values) -> {
            final Set<String> before = lastShown.put(address + " " + name, values);
            if (before != null && !before.equals(values) || isOneAnew(name, values)) {
                found.add(name);
            }
            values.forEach(value -> latestByName.put(name, value));
        });
    }

    // Whether the page gives all its forms' fields of this name one value, and another page gave them another
    private boolean isOneAnew(final String name, final Set<String> values) {
        if (values.size() != 1) {
            return false;
        }
        final String before = onePerPage.put(name, values.iterator().next());
        return before != null && !values.contains(before);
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
        final Optional<String> kept = hiddenNames.contains(name) ? cookies.apply(name) : Optional.empty();
        return kept.isPresent() || !found.contains(name) ? kept : Optional.ofNullable(latestByName.get(name));
    }
}
