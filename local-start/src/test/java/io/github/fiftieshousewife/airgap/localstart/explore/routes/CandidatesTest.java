package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.UniqueValueMarkers;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

// The values a try gives each field: a round gives every field its best, then changes each alone, and starts again
// when the route gains a field; an optional field is sent only in its own turn, its best first. A field's best is the
// settings', a value its name suggests, or one a page gave a field of its name; never the settings' for a route that
// deletes or creates. A field confirming another gets its value, and a pressed button is sent. A link whose fields
// have no value yet isn't ready; a form, and a route the settings give values for, always are.
class CandidatesTest {

    // Candidates with the values the settings give, no cookies and no SQL record, for the routes' other tests too
    static Candidates of(final Map<String, String> known) {
        return new Candidates(known, ignoredName -> Optional.empty(), SqlFacts.NONE);
    }

    private static Route route(final String method, final String path) throws MalformedURLException {
        return new Route(method, URI.create("http://localhost:8080" + path).toURL());
    }

    private static Page page(final String path) throws MalformedURLException {
        return new Page(URI.create("http://localhost:8080" + path).toURL(), 200, "");
    }

    @Test
    void sendsAnOptionalFieldOnlyInItsOwnTurnAndItsBestFirst() throws MalformedURLException {
        final Route route = route("GET", "/order_list.action");
        route.addField("name", "given");
        route.addOptional("staff.id");
        final Candidates candidates = of(Collections.emptyMap());
        final List<Map<String, String>> tries = new ArrayList<>();
        final List<Map.Entry<String, String>> changed = new ArrayList<>();
        for (int at = 0; at < 3; at++) {
            final Map<String, String> values = candidates.forTry(route);
            tries.add(values);
            changed.add(Turns.changedIn(route, values));
            route.tried(0, 200);
        }
        assertAll(
                () -> assertThat(tries.get(0)).containsOnlyKeys("name").containsEntry("name", "given"),
                () -> assertThat(tries.get(1)).containsOnlyKeys("name").doesNotContainEntry("name", "given"),
                () -> assertThat(tries.get(2)).containsEntry("name", "given").containsKey("staff.id"),
                () -> assertThat(changed.get(0)).isNull(),
                () -> assertThat(UniqueValueMarkers.isMarker(changed.get(2).getValue())).isTrue());
    }

    @Test
    void confirmsAFieldAndPressesTheButton() throws MalformedURLException {
        final Route form = route("POST", "/account/password")
                .pressing("save", Collections.singletonMap("save", "Save"));
        form.addInput("password", "", "password");
        form.addInput("passwordConfirm", "", "password");
        final Candidates candidates = of(Collections.singletonMap("password", "known"));
        final Map<String, String> best = candidates.forTry(form);
        form.tried(0, 200);
        form.tried(0, 200);
        assertAll(
                () -> assertThat(best).containsEntry("password", "known").containsEntry("passwordConfirm", "known")
                        .containsEntry("save", "Save"),
                () -> assertThat(candidates.forTry(form).get("passwordConfirm")).isNotEqualTo("known"));
    }

    @Test
    void neverOffersAValueTheApplicationHidAsAsterisks() throws MalformedURLException {
        final Route lines = route("GET", "/order-lines.jsp");
        lines.addField("orderId", "");
        final Candidates candidates = of(Collections.emptyMap());
        candidates.harvest(route("GET", "/settings"), new Page(URI.create("http://localhost:8080/settings").toURL(),
                200, "{\"orderId\":\"******\"}"), Collections.emptyList());
        assertThat(candidates.isReady(lines)).isFalse();
    }

    @Test
    void givesAFieldTheValuesPagesGaveAFieldOfItsName() throws MalformedURLException {
        final Route lines = route("GET", "/order-lines.jsp");
        lines.addField("orderId", "");
        final Route listed = route("GET", "/order-view.jsp");
        listed.addField("orderId", "A-17");
        final Candidates candidates = of(Collections.emptyMap());
        final boolean readyBefore = candidates.isReady(lines);
        candidates.harvest(route("GET", "/orders.jsp"), page("/orders.jsp"), Collections.singletonList(listed));
        assertAll(
                () -> assertThat(readyBefore).isFalse(),
                () -> assertThat(candidates.isReady(lines)).isTrue(),
                () -> assertThat(candidates.forTry(lines)).containsEntry("orderId", "A-17"));
    }

    @Test
    void neverWaitsForAFormNorARouteTheSettingsGiveValuesFor() throws MalformedURLException {
        final Route form = route("POST", "/orders/search");
        form.addField("text", "");
        final Route login = route("GET", "/login.jsp");
        login.addField("username", "");
        login.addField("url", "");
        final Candidates candidates = of(Collections.singletonMap("username", "admin"));
        assertThat(Arrays.asList(candidates.isReady(form), candidates.isReady(login))).containsOnly(true);
    }

    @Test
    void neverGivesTheSettingsValuesToARequestThatDeletesOrCreates() throws MalformedURLException {
        final Route delete = route("GET", "/user-delete.jsp")
                .pressing("delete", Collections.singletonMap("delete", "x"));
        delete.addField("username", "admin");
        final Route create = route("POST", "/addUser.do");
        create.addField("username", "");
        final Route edit = route("GET", "/user-edit.jsp");
        edit.addField("username", "");
        final Candidates candidates = of(Collections.singletonMap("username", "admin"));
        assertAll(
                () -> assertThat(candidates.forTry(delete).get("username")).isNotEqualTo("admin"),
                () -> assertThat(candidates.forTry(create).get("username")).isNotEqualTo("admin"),
                () -> assertThat(candidates.forTry(edit)).containsEntry("username", "admin"));
    }

    @Test
    void startsItsRoundsAgainWhenARouteGainsAField() throws MalformedURLException {
        final Route lines = route("GET", "/order-lines.jsp");
        final Candidates candidates = of(Collections.emptyMap());
        candidates.forTry(lines);
        lines.tried(0, 500);
        lines.addField("orderId", "A-17");
        assertThat(candidates.forTry(lines)).containsEntry("orderId", "A-17");
    }

    @Test
    void picksEachCandidateInTurnFromTheFirstGivenAndItsBestWhenNoneIsLeft() {
        final List<String> each = Arrays.asList("best", "second", "third");
        assertAll(
                () -> assertThat(Turns.pick(each, -1, 4)).isEqualTo("best"),
                () -> assertThat(Turns.pick(each, 1, 0)).isEqualTo("second"),
                () -> assertThat(Turns.pick(each, 1, 1)).isEqualTo("third"),
                () -> assertThat(Turns.pick(each, 1, 2)).isEqualTo("second"),
                () -> assertThat(Turns.pick(each, 0, 2)).isEqualTo("third"),
                () -> assertThat(Turns.pick(Collections.singletonList("only"), 1, 3)).isEqualTo("only"));
    }
}
