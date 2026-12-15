package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

// A hidden field is a token when a word of its name says so, when a cookie has its name, or when the same page shown
// again gives it another value that looks issued; it is sent with the cookie's value, else the latest a page gave. A
// row's key or id that differs from page to page, or a page whose rows changed, makes no token, and a field never seen
// hidden never takes a cookie's value.
// A run of 401s after a 2xx is a lost login; one from the start, broken by any other status, or one route's, isn't.
// Once the login's own path is known, a route under it that isn't a GET is left out, as one that ends the login.
class TokensTest {
    private final Map<String, String> jar = new HashMap<>();
    private final Tokens tokens = new Tokens(name -> Optional.ofNullable(jar.get(name)));

    private static Route hidden(final String path, final String name, final String value)
            throws MalformedURLException {
        final Route route = new Route("POST", URI.create("http://localhost:8080" + path).toURL());
        route.addInput(name, value, "hidden");
        return route;
    }

    @Test
    void findsATokenByItsNameAndSendsTheLatestValue() throws MalformedURLException {
        tokens.shown("/orders.jsp", Collections.singletonList(hidden("/order-delete.jsp", "_csrf", "first")));
        tokens.shown("/users.jsp", Collections.singletonList(hidden("/user-delete.jsp", "_csrf",
                "123e4567-e89b-12d3-a456-426614174000")));
        assertThat(tokens.latest("_csrf")).contains("123e4567-e89b-12d3-a456-426614174000");
    }

    @Test
    void findsATokenThatTheSamePageShownAgainReissues() throws MalformedURLException {
        tokens.shown("/orders.jsp", Collections.singletonList(hidden("/order-edit.jsp", "state", "a1b2c3d4e5f6g7")));
        tokens.shown("/orders.jsp", Collections.singletonList(hidden("/order-edit.jsp", "state", "h8i9j0k1l2m3n4")));
        assertThat(tokens.latest("state")).contains("h8i9j0k1l2m3n4");
    }

    @Test
    void sendsATokenTheCookieOfItsNameButNeverAFieldNeverSeenHidden() throws MalformedURLException {
        jar.put("sessionGuard", "fromTheCookie1");
        jar.put("username", "remembered");
        tokens.shown("/orders.jsp", Collections.singletonList(hidden("/order-edit.jsp", "sessionGuard", "fromForm1")));
        assertAll(
                () -> assertThat(tokens.latest("sessionGuard")).contains("fromTheCookie1"),
                () -> assertThat(tokens.latest("username")).isEmpty());
    }

    @Test
    void makesNoTokenOfARowsKeyNorOfAPageWhoseRowsChanged() throws MalformedURLException {
        tokens.shown("/user-view.jsp?id=1", Collections.singletonList(hidden("/user-edit.jsp", "user", "alice.smith")));
        tokens.shown("/user-view.jsp?id=2", Collections.singletonList(hidden("/user-edit.jsp", "user", "bob.jones")));
        tokens.shown("/orders.jsp", Arrays.asList(hidden("/order-edit.jsp", "orderKey", "2000-01-01"),
                hidden("/order-edit.jsp", "version", "7")));
        tokens.shown("/orders.jsp", Arrays.asList(hidden("/order-edit.jsp", "orderKey", "2000-01-02"),
                hidden("/order-edit.jsp", "version", "8")));
        assertAll(
                () -> assertThat(tokens.latest("user")).isEmpty(),
                () -> assertThat(tokens.latest("orderKey")).isEmpty(),
                () -> assertThat(tokens.latest("version")).isEmpty());
    }

    // request: its method, the status it got, such as "DELETE 200", and whether its route had a 2xx before
    private static void sent(final LostLogin login, final String request, final int times) throws IOException {
        final String[] parts = request.split(" ");
        for (int each = 0; each < times; each++) {
            final URL url = URI.create("http://localhost:8080/api/users/" + each).toURL();
            final Route route = new Route(parts[0], url);
            route.tried(0, parts.length > 2 ? 200 : 404);
            login.sent(route, new Page(url, Integer.parseInt(parts[1]), ""));
        }
    }

    @Test
    void isLostAfterARunOfRefusalsThatFollowsAResponse() throws IOException {
        final LostLogin fromTheStart = new LostLogin();
        sent(fromTheStart, "GET 401 before", 30);
        final LostLogin broken = new LostLogin();
        sent(broken, "GET 200", 1);
        sent(broken, "GET 401 before", 20);
        sent(broken, "GET 404", 1);
        sent(broken, "GET 401 before", 20);
        final LostLogin neverAnswered = new LostLogin();
        sent(neverAnswered, "GET 200", 1);
        sent(neverAnswered, "GET 403", 40);
        final LostLogin lost = new LostLogin();
        sent(lost, "DELETE 200", 1);
        sent(lost, "GET 401 before", 25);
        assertAll(
                () -> assertThat(fromTheStart.isLost()).isFalse(),
                () -> assertThat(broken.isLost()).isFalse(),
                () -> assertThat(neverAnswered.isLost()).isFalse(),
                () -> assertThat(lost.isLost()).isTrue());
    }

    @Test
    void isNotLostForOneRoutesRefusalsAgainAndAgain() throws IOException {
        final LostLogin login = new LostLogin();
        sent(login, "GET 200", 1);
        final Route loans = new Route("POST", URI.create("http://localhost:8080/api/loans").toURL());
        loans.tried(0, 200);
        IntStream.range(0, 30).forEach(ignoredAt -> login.sent(loans, new Page(loans.getUrl(), 403, "")));
        assertThat(login.isLost()).isFalse();
    }

    @Test
    void leavesOutEachRouteThatChangesTheLogin() throws MalformedURLException {
        final List<Route> known = new ArrayList<>();
        for (final String route : List.of("POST /api/twofactor/invalidate", "PUT /api/twofactor/configure",
                "GET /api/twofactor/configure", "POST /api/clients", "POST /api/twofactors")) {
            final String[] parts = route.split(" ");
            known.add(new Route(parts[0], URI.create("http://localhost:8080" + parts[1]).toURL()));
        }
        new LostLogin().madeUnder("/api/twofactor", known);
        assertThat(known).extracting(Route::key).containsExactly("GET /api/twofactor/configure", "POST /api/clients",
                "POST /api/twofactors");
    }
}
