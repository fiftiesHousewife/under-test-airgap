package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;

// The hidden fields that are tokens an application issues afresh as it shows pages and checks against the last it
// issued, such as one guarding against forged requests (a CSRF token), told from one that names a row (an id, a
// version, a key). A hidden field is a token when a word of its name says so (csrf, xsrf, token, nonce, authenticity),
// when a cookie has its name (the application keeps it in both, to check one against the other), or when the same page,
// shown again at the same address, gives it another value that looks issued: letters and digits, twelve or more. A
// token is sent with the cookie of its name, if the application keeps one (as Django's csrftoken and Angular's
// XSRF-TOKEN are kept), since a page may renew it without showing it in a form; else with the latest value any page
// gave it. Any other hidden field keeps its form's own, and a field never seen hidden, such as a login's user, never
// takes a cookie's value.
final class Tokens {

    private static final Set<String> TOKEN_WORDS = new HashSet<>(Arrays.asList("csrf", "xsrf", "token", "nonce",
            "authenticity"));
    private static final Pattern LOOKS_ISSUED = Pattern.compile("(?=.*\\p{L})(?=.*\\p{N})[A-Za-z0-9_+=/-]{12,}");

    private final Map<String, Set<String>> lastShown = new HashMap<>();
    private final Map<String, String> latestByName = new HashMap<>();
    private final Set<String> found = new HashSet<>();
    private final Set<String> hiddenNames = new HashSet<>();
    private final Function<String, Optional<String>> cookies;

    Tokens(final Function<String, Optional<String>> cookies) {
        this.cookies = cookies;
    }

    // Keeps the hidden values of the forms a page shown at this address gives
    void shown(final String address, final List<Route> named) {
        hiddenIn(named).forEach((name, values) -> {
            hiddenNames.add(name);
            final Set<String> before = lastShown.put(address + " " + name, values);
            if (Words.saysAny(name, TOKEN_WORDS) || isReissued(before, values)) {
                found.add(name);
            }
            values.forEach(value -> latestByName.put(name, value));
        });
    }

    // Whether the page shown again gave another value, each looking issued
    private static boolean isReissued(final Set<String> before, final Set<String> values) {
        return before != null && !before.equals(values)
                && values.stream().allMatch(value -> LOOKS_ISSUED.matcher(value).matches());
    }

    // The non-empty values the routes' hidden fields have, by name
    private static Map<String, Set<String>> hiddenIn(final List<Route> named) {
        final Map<String, Set<String>> hidden = new HashMap<>();
        named.forEach(route -> route.getFields().forEach((name, given) -> {
            if ("hidden".equals(route.inputOf(name)) && !given.isEmpty()) {
                hidden.computeIfAbsent(name, ignoredEach -> new LinkedHashSet<>()).add(given);
            }
        }));
        return hidden;
    }

    // The value to send a token by this name: its cookie's, else the latest a page gave; none if it is no token
    Optional<String> latest(final String name) {
        if (!hiddenNames.contains(name)) {
            return Optional.empty();
        }
        final Optional<String> kept = cookies.apply(name);
        return kept.isPresent() || !found.contains(name) ? kept : Optional.ofNullable(latestByName.get(name));
    }
}
