package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.prerequisites.MakersFirst;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// A route with no 2xx that just made progress goes before one untried, which goes before one with a 2xx; a route making
// no progress for a round of its fields and the patience is spent, and woken when another route gets its first 2xx
// A field first sent alone starts the route's round of tries again; the same field again doesn't, or a field an
// application rejects each time it is sent alone would keep the round at its start. A foundation run sends creates,
// updates and reads of one row by an id in the path, three tries each at most. A create an earlier run's prerequisite
// map names as a maker goes before every other route, after the makers it needs.
class BudgetTest {
    private static ExploreSettings settings(final boolean foundation) {
        final Map<String, Object> read = new LinkedHashMap<>();
        read.put("base", "http://localhost:8080");
        read.put("patience_per_route", 1);
        read.put("foundation", foundation);
        return ExploreSettings.of(read);
    }

    private static Route route(final String path, final String field) throws MalformedURLException {
        final Route route = new Route("POST", URI.create("http://localhost:8080" + path).toURL());
        route.addField(field, "");
        return route;
    }

    private static void spend(final Budget budget, final Route route) {
        for (int at = 0; at < 3; at++) {
            tried(budget, route, 404);
        }
    }

    private static void tried(final Budget budget, final Route route, final int status) {
        final boolean unanswered = route.getAnswered() == 0;
        route.tried(0, status);
        budget.counted(route, 0, unanswered && route.getAnswered() > 0);
    }

    @Test
    void spendsOnProgressThenUntriedThenRoutesWithNo2xxAndWakesTheSpentOnAFirst2xx() throws MalformedURLException {
        final Route clients = route("/clients", "name");
        final Route loans = route("/loans", "clientId");
        final Budget budget = new Budget(settings(false), Arrays.asList(clients, loans), MakersFirst.none());
        for (int at = 0; at < 3; at++) {
            tried(budget, loans, 400);
        }
        final boolean spent = budget.isSpent(loans);
        tried(budget, clients, 200);
        loans.tried(1, 400);
        budget.counted(loans, 1, false);
        assertAll(
                () -> assertThat(spent).isTrue(),
                () -> assertThat(budget.isSpent(loans)).isFalse(),
                () -> assertThat(budget.priority(loans)).isGreaterThan(budget.priority(route("/groups", "name"))),
                () -> assertThat(budget.priority(route("/groups", "name"))).isGreaterThan(budget.priority(clients)));
    }

    @Test
    void startsItsRoundAgainOnlyForAFieldNewlySentAlone() throws IOException {
        final Route route = new Route("POST", URI.create("http://localhost:8080/api/products").toURL());
        route.addField("legacyMapping", "");
        route.addField("name", "");
        route.tried(0, 400);
        route.sendAlone("legacyMapping");
        final int afterFirst = route.roundTries();
        route.tried(0, 400);
        route.sendAlone("legacyMapping");
        assertAll(
                () -> assertThat(afterFirst).isZero(),
                () -> assertThat(route.roundTries()).isEqualTo(1),
                () -> assertThat(route.isOptional("legacyMapping")).isTrue());
    }

    @Test
    void spendsARouteInAFoundationRunAfterThreeTriesWhateverItFinds() throws MalformedURLException {
        final Route loans = route("/loans", "clientId");
        final Budget budget = new Budget(settings(true), Collections.singletonList(loans), MakersFirst.none());
        for (int at = 0; at < Budget.MOST_FOUNDATION_TRIES; at++) {
            loans.tried(1, 400);
            budget.counted(loans, 1, false);
        }
        assertThat(budget.isSpent(loans)).isTrue();
    }

    @Test
    void sendsCreatesUpdatesAndReadsByAnIdInThePath() throws MalformedURLException {
        final List<Route> routes = Arrays.asList(sent("POST", "/loans"), sent("PUT", "/loans/%7BloanId%7D"),
                sent("GET", "/loans/%7BloanId%7D"), sent("GET", "/loans"), sent("DELETE", "/loans/%7BloanId%7D"));
        assertThat(routes.stream().filter(Budget::isSentInAFoundationRun).map(Route::key).collect(Collectors.toList()))
                .containsExactly("POST /loans", "PUT /loans/%7BloanId%7D", "GET /loans/%7BloanId%7D");
    }

    private static Route sent(final String method, final String path) throws MalformedURLException {
        return new Route(method, Urls.of("http://localhost:8080" + path));
    }

    @Test
    void sendsTheMakersAnEarlierMapNamesFirstAndTheMakersTheyNeedBeforeThem() throws MalformedURLException {
        final Route clients = route("/clients", "name");
        final Route loans = route("/loans", "clientId");
        final Route groups = route("/groups", "name");
        final Budget budget = new Budget(settings(false), Arrays.asList(clients, loans, groups), MakersFirst.of(
                (Map<?, ?>) JsonText.parse("{\"endpoints\": {\"GET /loans/{loanId}\": [{\"made_by\": [\"POST /loans\"],"
                        + " \"needs\": [{\"made_by\": [\"POST /clients\"]}]}]}}")));
        final boolean clientsFirst = budget.priority(clients) > budget.priority(groups);
        final boolean loansWait = budget.priority(loans) <= budget.priority(groups);
        tried(budget, clients, 200);
        assertAll(
                () -> assertThat(clientsFirst).isTrue(),
                () -> assertThat(loansWait).isTrue(),
                () -> assertThat(budget.priority(loans)).isGreaterThan(budget.priority(groups)));
    }

    @Test
    void putsARouteInFrontOnceForEachTableItLackedThatAnotherRouteWrites() throws MalformedURLException {
        final Route loans = route("/loans", "productId");
        final Budget budget = new Budget(settings(false), Collections.singletonList(loans), MakersFirst.none());
        final Function<String, Set<String>> lacked = key -> new HashSet<>(Arrays.asList("clients", "products"));
        spend(budget, loans);
        budget.wrote(Collections.singleton("clients"), lacked);
        final boolean woken = !budget.isSpent(loans);
        spend(budget, loans);
        budget.wrote(Collections.singleton("clients"), lacked);
        final boolean wokenAgainByClients = !budget.isSpent(loans);
        budget.wrote(Collections.singleton("products"), lacked);
        assertAll(
                () -> assertThat(woken).isTrue(),
                () -> assertThat(wokenAgainByClients).isFalse(),
                () -> assertThat(budget.isSpent(loans)).isFalse(),
                () -> assertThat(budget.priority(loans)).isGreaterThan(budget.priority(route("/groups", "name"))));
    }
}
