package io.github.fiftieshousewife.airgap.localstart.explore;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.net.HttpURLConnection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

// The cookies the application set, as a browser keeps them, and the headers that go back with them: the Cookie header,
// and a CSRF token kept in a cookie named XSRF-TOKEN sent back as X-XSRF-TOKEN, as Spring Security's
// CookieCsrfTokenRepository, Angular and Axios name them, for an application that checks the two match
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Header and cookie names are ASCII, matched in any case"
        + " as HTTP says")
final class Cookies {

    private static final String TOKEN_COOKIE = "XSRF-TOKEN";

    private final Map<String, String> kept = new LinkedHashMap<>();

    Optional<String> named(final String name) {
        return Optional.ofNullable(kept.get(name));
    }

    // Keeps each cookie the response sets, by its header named in any case, as header names are
    void keepFrom(final HttpURLConnection connection) {
        connection.getHeaderFields().forEach((name, values) -> {
            if ("set-cookie".equalsIgnoreCase(name)) {
                values.forEach(this::keep);
            }
        });
    }

    Map<String, String> headers() {
        final Map<String, String> headers = new LinkedHashMap<>();
        final List<String> pairs = new ArrayList<>();
        kept.forEach((name, value) -> {
            pairs.add(name + "=" + value);
            if (TOKEN_COOKIE.equals(name.toUpperCase(Locale.ROOT))) {
                headers.put("X-" + TOKEN_COOKIE, value);
            }
        });
        headers.put("Cookie", String.join("; ", pairs));
        return headers;
    }

    private void keep(final String cookie) {
        final String pair = cookie.split(";", 2)[0];
        final int equals = pair.indexOf('=');
        if (equals > 0) {
            kept.put(pair.substring(0, equals).trim(), pair.substring(equals + 1).trim());
        }
    }
}
