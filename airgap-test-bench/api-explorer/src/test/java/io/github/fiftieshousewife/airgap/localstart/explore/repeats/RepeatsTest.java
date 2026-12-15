package io.github.fiftieshousewife.airgap.localstart.explore.repeats;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Collections;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A request sent again with the same values is answered with the response it got, until a request writes to the
// database; the same route with other values is sent, as is a request whose response can change with no write
class RepeatsTest {

    private static final String ROUTE = "GET /api/deposits/calculate";
    private static final Map<String, String> TERM = Collections.singletonMap("months", "4354253");

    @Test
    void answersARepeatFromItsResponseUntilARequestWrites() throws MalformedURLException {
        final Repeats repeats = new Repeats();
        final Page page = new Page(URI.create("http://localhost:8080/api/deposits/calculate").toURL(), 200, "{}");
        repeats.kept(ROUTE, TERM, page);
        repeats.wrote(false);
        final boolean beforeAWrite = repeats.unchanged(ROUTE, TERM).isPresent();
        final boolean otherValues = repeats.unchanged(ROUTE, Collections.singletonMap("months", "12")).isPresent();
        repeats.wrote(true);
        assertAll(
                () -> assertThat(beforeAWrite).isTrue(),
                () -> assertThat(otherValues).isFalse(),
                () -> assertThat(repeats.unchanged(ROUTE, TERM)).isEmpty());
    }

    @Test
    void sendsAgainARequestWhoseResponseCanChangeWithNoWrite() throws MalformedURLException {
        final Repeats repeats = new Repeats();
        final URI address = URI.create("http://localhost:8080/api/deposits/calculate");
        repeats.kept(ROUTE, TERM, new Page(address.toURL(), 401, ""));
        final boolean signedOut = repeats.unchanged(ROUTE, TERM).isPresent();
        repeats.kept(ROUTE, TERM, new Page(address.toURL(), 503, ""));
        assertAll(
                () -> assertThat(signedOut).isFalse(),
                () -> assertThat(repeats.unchanged(ROUTE, TERM)).isEmpty());
    }

    // A route sent a fresh row's id in place of the one chosen: a repeat chosen with the same values is answered
    @Test
    void answersARepeatChosenWithTheValuesARouteWasGivenAFreshRowFor() throws MalformedURLException {
        final Repeats repeats = new Repeats();
        final Map<String, String> fresh = Collections.singletonMap("months", "7");
        repeats.kept(ROUTE, fresh, new Page(URI.create("http://localhost:8080/api/deposits/calculate").toURL(), 400,
                "{}"));
        repeats.keptAs(ROUTE, TERM, fresh);
        assertThat(repeats.unchanged(ROUTE, TERM)).isPresent();
    }

    // A 403 the same request gets twice with nothing written between is the application's rule, not a lost session
    @Test
    void answersARepeatFromASecondIdenticalBlock() throws MalformedURLException {
        final Repeats repeats = new Repeats();
        final URI address = URI.create("http://localhost:8080/api/deposits/calculate");
        repeats.kept(ROUTE, TERM, new Page(address.toURL(), 403, "{\"error\":\"closed\"}"));
        final boolean once = repeats.unchanged(ROUTE, TERM).isPresent();
        repeats.kept(ROUTE, TERM, new Page(address.toURL(), 403, "{\"error\":\"closed\"}"));
        final boolean twice = repeats.unchanged(ROUTE, TERM).isPresent();
        repeats.wrote(true);
        repeats.kept(ROUTE, TERM, new Page(address.toURL(), 403, "{\"error\":\"closed\"}"));
        assertAll(
                () -> assertThat(once).isFalse(),
                () -> assertThat(twice).isTrue(),
                () -> assertThat(repeats.unchanged(ROUTE, TERM)).isEmpty());
    }
}
