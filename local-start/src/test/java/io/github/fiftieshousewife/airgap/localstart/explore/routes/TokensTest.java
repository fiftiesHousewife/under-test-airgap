package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// A hidden field is a token when a word of its name says so, when a cookie has its name, or when the same page shown
// again gives it another value that looks issued; it is sent with the cookie's value, else the latest a page gave. A
// row's key or id that differs from page to page, or a page whose rows changed, makes no token, and a field never seen
// hidden never takes a cookie's value.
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
}
