package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Join;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Lend;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Named;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Priced;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.PricedByNumber;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.PricedFromApi;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Choice;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.Route;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.RowsNeeded;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class RowsNeededTest {

    @Test
    @DisplayName("A body field passed to a repository's find on the route needs a row of that repository's table")
    void findsTheRowsTheRouteNeeds() {
        assertThat(needed(new Lend(null, null, null), "{\"productId\":1,\"clientId\":2,\"day\":\"2024-05-01\"}"))
                .containsExactly("productId -> m_product", "clientId -> m_client");
    }

    @Test
    @DisplayName("A path's variable passed to a repository's find needs a row of that repository's table")
    void findsTheRowsAPathsVariableNeeds() {
        assertThat(needed(new Priced(), "{\"price\":5}")).containsExactly("productId -> m_product");
    }

    @Test
    @DisplayName("A path's variable of a primitive type, boxed for the find, needs a row of the repository's table")
    void findsTheRowsABoxedPathsVariableNeeds() {
        assertThat(needed(new PricedByNumber(), "{}")).containsExactly("productId -> m_product");
    }

    @Test
    @DisplayName("A path's variable bound only on the interface the handler implements needs a row too")
    void findsTheRowsAPathsVariableBoundOnAnInterfaceNeeds() {
        assertThat(needed(new PricedFromApi(), "{}")).containsExactly("productId -> m_product");
    }

    @Test
    @DisplayName("A field checked only when it is sent, which the route leaves out, needs no row")
    void needsNoRowForAFieldTheRouteLeavesOut() {
        assertThat(needed(new Join(), "{\"clientId\":2,\"groupId\":3}")).containsExactly("clientId -> m_client");
    }

    @Test
    @DisplayName("A check that a value is unused, and a find of two fields, need no row")
    void needsNoRowForAnExistsCheckOrAFindOfTwoFields() {
        assertThat(needed(new Named(), "{\"productId\":1,\"name\":\"x\"}")).isEmpty();
    }

    @Test
    @DisplayName("On a route to a throw whose last gate is a find's missing row, the find's field needs a row")
    void findsTheRowAThrowOfAMissingRowNeeds() {
        assertThat(neededOnThrow(new Join(), "{\"clientId\":2}", ""))
                .containsExactly("clientId -> m_client");
    }

    @Test
    @DisplayName("On a route to the throw of a value already used, the find that found it needs no row")
    void needsNoRowForTheThrowOfAValueUsed() {
        assertThat(neededOnThrow(new Lend(null, null, null),
                "{\"productId\":1,\"clientId\":2,\"externalId\":\"x\"}", "external.id.taken"))
                .doesNotContain("externalId -> m_product", "no route");
    }

    private static List<String> neededOnThrow(final Object handler, final String start, final String thrown) {
        final List<Route> routes = GraphSolves.throwsOf(handler, start, thrown);
        return routes.isEmpty()
                ? Collections.singletonList("no route")
                : texts(new RowsNeeded(new DbRows(WalkFixtures::walker)).of(routes.get(0)));
    }

    private static List<String> texts(final Map<String, String> needed) {
        return needed.entrySet()
                .stream()
                .map(e -> e.getKey() + " -> " + e.getValue())
                .collect(Collectors.toList());
    }

    private static List<String> needed(final Object handler, final String start) {
        final Choice chosen = GraphSolves.offline(handler, "create", start)
                .stream()
                .filter(c -> c.getRoute() != null)
                .findFirst()
                .orElseThrow(IllegalStateException::new);
        return texts(new RowsNeeded(new DbRows(WalkFixtures::walker), GraphSolves.paths(handler, "create"))
                .of(chosen.getRoute()));
    }
}
