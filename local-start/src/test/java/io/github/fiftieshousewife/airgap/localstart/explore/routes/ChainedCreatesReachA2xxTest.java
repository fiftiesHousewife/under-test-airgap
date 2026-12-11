package io.github.fiftieshousewife.airgap.localstart.explore.routes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.ScriptedApi.Rule;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

// Each create that needs a row another create makes, its operation as its document describes it, responded to by a
// server that applies the rules the real application applied with the bodies it recorded: the explorer gets a 2xx
// within a few rounds of the operation's fields
class ChainedCreatesReachA2xxTest {

    private static final int MOST = 60;
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    // A savings account needs a savings product, and the application has none until the explorer makes one: the
    // product's key, which the insert generated, is what the account's lookup of its product finds
    @Test
    void createsASavingsAccountForAProductItsRowsHold() throws IOException {
        final ScriptedApi products = new ScriptedApi("savingsproducts");
        final ScriptedApi accounts = products.then("savingsaccounts");
        products.triesUntilA2xx(ignoredSent -> {
            products.inserted("productId", "3");
            return ScriptedApi.created("{\"resourceId\": 3}");
        }, 1);
        assertThat(accounts.triesUntilA2xx(ScriptedApi.server("{\"savingsId\": 1, \"resourceId\": 1}",
                new Rule(sent -> !NUMBER.matcher(sent.getOrDefault("productId", "")).matches(), 400,
                        "savingsaccounts-product-mandatory"),
                new Rule(sent -> !"3".equals(sent.get("productId")), 404, "savingsaccounts-product-missing")), MOST))
                .anyMatch(outcome -> outcome.startsWith("2"));
    }

    // A business rule between two fields' examples fails every try that sends both, with a 403 naming one in words
    @Test
    void leavesOutAnExampleA403SaysBreaksARule() throws IOException {
        final ScriptedApi api = new ScriptedApi("loanproducts");
        assertThat(api.triesUntilA2xx(ScriptedApi.server("{\"resourceId\": 1}",
                new Rule(sent -> sent.containsKey("fixedLength"), 403, "loanproducts-fixed-length-rule")),
                MOST)).anyMatch(outcome -> outcome.startsWith("2"));
    }

    // A loan needs a product the rows hold, and a version of the application drops fields its document still lists
    @Test
    void createsALoanForAProductItsRowsHoldLeavingOutFieldsTheApplicationDropped() throws IOException {
        final ScriptedApi products = new ScriptedApi("loanproducts");
        final ScriptedApi loans = products.then("loans");
        products.triesUntilA2xx(ignoredSent -> {
            products.inserted("productId", "5");
            return ScriptedApi.created("{\"resourceId\": 5}");
        }, 1);
        assertThat(loans.triesUntilA2xx(ScriptedApi.server("{\"loanId\": 1, \"resourceId\": 1}",
                new Rule(sent -> sent.keySet().stream().anyMatch(name -> name.startsWith("buyDownFee")
                        || name.startsWith("capitalizedIncome")), 400, "loans-fields-not-supported"),
                new Rule(sent -> !NUMBER.matcher(sent.getOrDefault("productId", "")).matches(), 400,
                        "loans-product-mandatory"),
                new Rule(sent -> !"5".equals(sent.get("productId")), 404, "loans-product-missing")), MOST))
                .anyMatch(outcome -> outcome.startsWith("2"));
    }

    private static Route posted(final String path, final String field) throws IOException {
        final Route route = new Route("POST", URI.create("http://localhost:8080" + path).toURL());
        route.addField(field, "");
        return route;
    }

    // A route with no 2xx whose value reached a query that found no row, in a table in which none has been seen,
    // waits once its tries stop making progress: other routes go first, so its tries are kept for once a create makes
    // the row; with none left, it goes. While its tries make progress it doesn't wait, as the next may leave the value
    // out, or the lookup may be the create's own check on its table
    @Test
    void sendsOtherRoutesBeforeOneWaitingForRowsAndItOnceNoneIsLeft() throws IOException {
        final RouteTable routes = RouteTable.seeded(ExploreSettings.of((Map<?, ?>) JsonText.parse(
                "{\"base\": \"http://localhost:8080\", \"start\": []}")), Collections.emptyList(), null);
        final Route loans = posted("/loans", "clientId");
        final Route clients = posted("/clients", "name");
        routes.add(loans);
        routes.add(clients);
        routes.counted(loans, new Page(loans.getUrl(), 404, ""), 1);
        routes.wrote(Collections.emptySet(), Facts.lacking("POST /loans", "client"), ignoredRoute -> false);
        final Route whileProgressing = routes.next(ignoredRoute -> true);
        routes.counted(loans, new Page(loans.getUrl(), 404, ""), 0);
        final Route whileWaiting = routes.next(ignoredRoute -> true);
        routes.all().remove(clients);
        assertAll(
                () -> assertThat(whileProgressing).isSameAs(loans),
                () -> assertThat(whileWaiting).isSameAs(clients),
                () -> assertThat(routes.next(ignoredRoute -> true)).isSameAs(loans));
    }

    // What a request's SQL showed: the tables every endpoint's queries found no row in, and the endpoint that waits
    // for rows in them
    static final class Facts implements SqlFacts {

        private final Set<String> empty;
        private final String waiting;

        private Facts(final Set<String> empty, final String waiting) {
            this.empty = empty;
            this.waiting = waiting;
        }

        static SqlFacts foundEmpty(final String... tables) {
            return new Facts(new LinkedHashSet<>(Arrays.asList(tables)), "");
        }

        // The endpoint lacks rows in the tables; no other endpoint lacks any
        static SqlFacts lacking(final String endpoint, final String... tables) {
            return new Facts(new LinkedHashSet<>(Arrays.asList(tables)), endpoint);
        }

        @Override
        public Optional<List<String>> apply(final String endpoint, final String field) {
            return Optional.empty();
        }

        @Override
        public Set<String> foundEmpty(final String endpoint) {
            return Collections.unmodifiableSet(empty);
        }

        @Override
        public Set<String> lacking(final String endpoint) {
            return endpoint.equals(waiting) ? Collections.unmodifiableSet(empty) : Collections.emptySet();
        }
    }
}
