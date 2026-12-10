package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import lombok.Getter;

/**
 * How the loop explores an application once each start is ready (the settings' {@code explore}): its address, on this
 * machine only; the pages to start from; values to give fields by their name, such as a login's; words of addresses
 * never to request, always logging out and a login's picture check (a CAPTCHA), which the explorer never fetches, and
 * the project's own; how many requests to send at most, a number for each route the explorer knows, so the limit grows
 * with the application (see #mostRequests); how many requests a route may get, beyond a round of its fields, that make
 * no progress (see Budget); the application's API document, if the explorer can't find it itself;
 * whether Spring Security is to accept any password for a user the application holds, so a password the explorer
 * changes can't lock it out (see AgentPasswords);
 * headers to send with every request, such as an API's login or its tenant's name, never written in a log; and the
 * claims of the token the explorer sends where a login server's signing keys are stood in for; the bodies to send
 * creates the explorer can't make itself, by method and path (see GivenBody); a login no page holds, the path a form
 * is posted to and its fields, whose values are in values; whether it is a foundation run (see Budget); and the routes
 * to send alone, with the makers an earlier map names for them (see MakersFirst#sends).
 */
@Getter
@SuppressFBWarnings(value = "HARD_CODE_PASSWORD", justification = "The passwords setting's name and its two values,"
        + " any and checked: no password is held")
public final class ExploreSettings {

    static final List<String> KEYS = Arrays.asList("base", "start", "values", "avoid", "requests_per_route", "routes",
            "patience_per_route", "openapi", "headers", "passwords", "token_claims", "bodies", "login", "foundation");
    private static final List<String> LOCAL = Arrays.asList("localhost", "127.0.0.1", "[::1]");
    private static final List<String> TOTALS = Arrays.asList("requests", "patience");
    private static final int DEFAULT_REQUESTS_PER_ROUTE = 10;
    private static final List<String> AVOIDED = Arrays.asList("logout", "exit", "captcha", "kaptcha",
            "validatecode", "verifycode");
    private static final int DEFAULT_PATIENCE_PER_ROUTE = 3;

    private final URL base;
    private final List<String> start;
    private final Map<String, String> values;
    private final List<String> avoid;
    private final int requestsPerRoute;
    private final int patiencePerRoute;
    private final String openapi;
    private final Map<String, String> headers;
    private final boolean anyPassword;
    private final Map<?, ?> tokenClaims;
    private final Map<?, ?> bodies;
    private final String loginPath;
    private final List<String> loginFields;
    private final boolean foundation;
    private final List<String> routes;

    private ExploreSettings(final Map<?, ?> read) throws MalformedURLException {
        this.base = Urls.of(Values.text(read, "base", ""));
        this.start = read.containsKey("start") ? Values.texts(read, "start") : Collections.singletonList("/");
        this.values = Collections.unmodifiableMap(Values.textMap(read, "values"));
        final List<String> avoided = new ArrayList<>(AVOIDED);
        avoided.addAll(Values.texts(read, "avoid"));
        this.avoid = Collections.unmodifiableList(avoided);
        this.requestsPerRoute = Values.number(read, "requests_per_route", DEFAULT_REQUESTS_PER_ROUTE);
        this.patiencePerRoute = Values.number(read, "patience_per_route", DEFAULT_PATIENCE_PER_ROUTE);
        this.openapi = Values.text(read, "openapi", "");
        this.headers = Collections.unmodifiableMap(Values.textMap(read, "headers"));
        this.anyPassword = isAny(Values.text(read, "passwords", "checked"));
        this.tokenClaims = Collections.unmodifiableMap(Values.map(read, "token_claims"));
        this.bodies = Collections.unmodifiableMap(Values.map(read, "bodies"));
        this.loginPath = Values.text(Values.map(read, "login"), "path", "");
        this.loginFields = Collections.unmodifiableList(Values.texts(Values.map(read, "login"), "fields"));
        this.foundation = Boolean.TRUE.equals(read.get("foundation"));
        this.routes = Collections.unmodifiableList(Values.texts(read, "routes"));
    }

    /**
     * @param read the settings' {@code explore} object, empty if they have none
     * @return how to explore, or null if they say nothing of it
     * @throws IllegalArgumentException if its base isn't an http address on this machine, or it has a key it shouldn't
     */
    public static ExploreSettings of(final Map<?, ?> read) {
        if (read.isEmpty()) {
            return null;
        }
        noTotals(read);
        Values.onlyKnown(read, KEYS, "explore");
        try {
            return onThisMachine(new ExploreSettings(read));
        } catch (MalformedURLException wrong) {
            throw new IllegalArgumentException("explore's base isn't an address: " + wrong.getMessage(), wrong);
        }
    }

    // The most requests the explorer may send while it knows that many routes
    public int mostRequests(final int routes) {
        return requestsPerRoute * routes;
    }

    // A total, as the settings once gave, would be read as a number for each route if it were taken under a new name
    private static void noTotals(final Map<?, ?> read) {
        TOTALS.stream().filter(read::containsKey).findFirst().ifPresent(total -> {
            throw new IllegalArgumentException("explore's " + total + " is now " + total + "_per_route: a number"
                    + " for each route the explorer knows, so the limit grows with the application");
        });
    }

    // Whether the explorer may send a request to the address: on the application's host and port, holding no word to
    // avoid, in any case
    @SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "An address is matched to the words to avoid in"
            + " any case, so that more is avoided, never less")
    public boolean allows(final URL url) {
        final String address = url.toString().toLowerCase(Locale.ROOT);
        return base.getHost().equals(url.getHost()) && base.getPort() == url.getPort()
                && avoid.stream().noneMatch(address::contains);
    }

    // Whether the explorer may send a route: its address allowed, its method one the JDK's HTTP client sends, so not
    // PATCH, and the button it presses named by no word to avoid, such as a test that sends a message
    @SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "A button is matched to the words to avoid in any"
            + " case, so that more is avoided, never less")
    boolean allows(final Route route) {
        final String button = route.getButton().toLowerCase(Locale.ROOT);
        return allows(route.getUrl()) && !"PATCH".equals(route.getMethod())
                && avoid.stream().noneMatch(button::contains) && isSentInThisRun(route);
    }

    private boolean isSentInThisRun(final Route route) {
        return !foundation || Budget.isSentInAFoundationRun(route);
    }

    private static boolean isAny(final String passwords) {
        if (!"any".equals(passwords) && !"checked".equals(passwords)) {
            throw new IllegalArgumentException("explore's passwords is any or checked, not '" + passwords + "'");
        }
        return "any".equals(passwords);
    }

    private static ExploreSettings onThisMachine(final ExploreSettings settings) {
        if (!"http".equals(settings.base.getProtocol()) || !LOCAL.contains(settings.base.getHost())) {
            throw new IllegalArgumentException("explore's base must be an http address on this machine"
                    + " (localhost, 127.0.0.1 or [::1]): '" + settings.base + "'");
        }
        return settings;
    }
}
