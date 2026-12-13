package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.web.Urls;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

// Routes go first and are spent as Budget's comment says; twenty tries spend a route, twice as many while chopping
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
        IntStream.range(0, 3).forEach(ignoredAt -> tried(budget, route, 404));
    }

    private static void progressed(final Budget budget, final Route route, final int times) {
        for (int at = 0; at < times; at++) {
            route.tried(1, 400);
            budget.counted(route, 1);
        }
    }

    private static void tried(final Budget budget, final Route route, final int status) {
        route.tried(0, status);
        budget.counted(route, 0);
    }

    @Test
    void spendsOnProgressThenUntriedThenRoutesWithNo2xx() throws MalformedURLException {
        final Route clients = route("/clients", "name");
        final Route loans = route("/loans", "clientId");
        final Budget budget = new Budget(settings(false), Arrays.asList(clients, loans));
        spend(budget, loans);
        final boolean spent = budget.isSpent(loans);
        tried(budget, clients, 200);
        progressed(budget, loans, 1);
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
    void spendsARouteAfterTwentyTriesUnlessChoppingAndInAFoundationRunAfterThree() throws MalformedURLException {
        final Route loans = route("/loans", "clientId");
        final Route orders = route("/orders", "clientId");
        final Budget budget = new Budget(settings(false), Collections.singletonList(loans));
        final Budget foundation = new Budget(settings(true), Collections.singletonList(orders));
        progressed(budget, loans, Budget.MOST_TRIES);
        progressed(foundation, orders, Budget.MOST_FOUNDATION_TRIES);
        final boolean spent = budget.isSpent(loans);
        budget.wrote(Collections.emptySet(), SqlFacts.NONE, loans.key()::equals);
        assertAll(
                () -> assertThat(spent).isTrue(),
                () -> assertThat(budget.isSpent(loans)).isFalse(),
                () -> assertThat(foundation.isSpent(orders)).isTrue());
    }

    @Test
    void sendsCreatesUpdatesAndReadsByAnIdInThePath() throws MalformedURLException {
        final List<Route> routes = Arrays.asList(sent("POST", "/loans"), sent("PUT", "/loans/%7BloanId%7D"),
                sent("GET", "/loans/%7BloanId%7D"), sent("GET", "/loans"), sent("DELETE", "/loans/%7BloanId%7D"));
        assertThat(routes.stream().filter(Words::isSentInAFoundationRun).map(Route::key).collect(Collectors.toList()))
                .containsExactly("POST /loans", "PUT /loans/%7BloanId%7D", "GET /loans/%7BloanId%7D");
    }

    // A route the creates ran is spent at once, unless a chop is on for it, which finds the fields it rejects
    @Test
    void spendsARouteTheCreatesRanUnlessAChopIsOnForIt() throws MalformedURLException {
        final Route clients = route("/clients", "name");
        final Route loans = route("/loans", "clientId");
        final Budget budget = new Budget(settings(false), Arrays.asList(clients, loans));
        final boolean before = budget.isSpent(clients);
        budget.created(clients.key());
        budget.created(loans.key());
        budget.wrote(Collections.emptySet(), SqlFacts.NONE, loans.key()::equals);
        assertAll(
                () -> assertThat(before).isFalse(),
                () -> assertThat(budget.isSpent(clients)).isTrue(),
                () -> assertThat(budget.isSpent(loans)).isFalse());
    }

    private static Route sent(final String method, final String path) throws MalformedURLException {
        return new Route(method, Urls.of("http://localhost:8080" + path));
    }

    @Test
    void putsARouteInFrontOnceForEachTableItLackedThatAnotherRouteWrites() throws MalformedURLException {
        final Route loans = route("/loans", "productId");
        final Budget budget = new Budget(settings(false), Collections.singletonList(loans));
        final SqlFacts lacked = ChainedCreatesReachA2xxTest.Facts.foundEmpty("clients", "products");
        spend(budget, loans);
        budget.wrote(Collections.singleton("clients"), lacked, ignoredRoute -> false);
        final boolean woken = !budget.isSpent(loans);
        spend(budget, loans);
        budget.wrote(Collections.singleton("clients"), lacked, ignoredRoute -> false);
        final boolean wokenAgainByClients = !budget.isSpent(loans);
        budget.wrote(Collections.singleton("products"), lacked, ignoredRoute -> false);
        assertAll(
                () -> assertThat(woken).isTrue(),
                () -> assertThat(wokenAgainByClients).isFalse(),
                () -> assertThat(budget.isSpent(loans)).isFalse(),
                () -> assertThat(budget.priority(loans)).isGreaterThan(budget.priority(route("/groups", "name"))));
    }

}
