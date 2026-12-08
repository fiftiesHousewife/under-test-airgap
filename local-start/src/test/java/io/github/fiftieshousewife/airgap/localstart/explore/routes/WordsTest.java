package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.net.MalformedURLException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

// A name's words are split at a change of case, between letters and digits and at anything else, and matched whole:
// add is not in address, nor ban in bank, nor back in feedback. A route's path and button say whether it deletes,
// which waits until every other route has been tried, and whether it deletes, locks or creates, which the settings'
// values are kept from.
class WordsTest {

    private static final Set<String> VERBS = new HashSet<>(Arrays.asList("add", "ban", "back", "delete"));

    private static Route route(final String path, final String button) throws MalformedURLException {
        final Route route = new Route("POST", URI.create("http://localhost:8080" + path).toURL());
        return button.isEmpty() ? route : route.pressing(button, Collections.singletonMap(button, "x"));
    }

    @Test
    void splitsANameIntoWordsAndMatchesThemWhole() {
        assertAll(
                () -> assertThat(Words.of("/userDelete2.do")).containsExactly("user", "delete", "2", "do"),
                () -> assertThat(Words.of("XMLHttp_request")).containsExactly("xmlhttp", "request"),
                () -> assertThat(Words.saysAny("/bank/address-book.jsp", VERBS)).isFalse(),
                () -> assertThat(Words.saysAny("sendFeedback", VERBS)).isFalse(),
                () -> assertThat(Words.saysAny("/user-delete.jsp", VERBS)).isTrue(),
                () -> assertThat(Words.saysAny("AddUser", VERBS)).isTrue());
    }

    @Test
    void saysWhatARouteDoesByItsPathAndButton() throws MalformedURLException {
        assertAll(
                () -> assertThat(Words.destroys(route("/orders.jsp", "removeLine"))).isTrue(),
                () -> assertThat(Words.destroys(route("/order-delete.jsp", ""))).isTrue(),
                () -> assertThat(Words.destroys(route("/user-lock.jsp", ""))).isFalse(),
                () -> assertThat(Words.notForSettings(route("/user-lock.jsp", ""))).isTrue(),
                () -> assertThat(Words.notForSettings(route("/users.jsp", "create"))).isTrue(),
                () -> assertThat(Words.notForSettings(route("/user-edit.jsp", "save"))).isFalse(),
                () -> assertThat(Words.notForSettings(route("/block-list.jsp", ""))).isFalse());
    }
}
