package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Join;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Lend;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Prerequisite;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Prerequisites;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class PrerequisitesTest {

    private static final List<PathTo> PATHS = WalkFixtures.walker()
            .paths(Type.getInternalName(Lend.class), "create", "(Ljava/lang/String;)Ljava/util/List;");

    @Test
    @DisplayName("A body field passed to a repository's find needs a row of that repository's table")
    void findsTheRowsTheBodyRefersTo() {
        assertThat(tablesFor("{\"productId\":1,\"clientId\":2}"))
                .containsExactly("productId -> m_product", "clientId -> m_client");
    }

    @Test
    @DisplayName("A find whose row must not exist, such as a check that a value is unused, needs no row")
    void needsNoRowForAValueThatMustBeUnused() {
        assertThat(tablesFor("{\"productId\":1,\"clientId\":2,\"externalId\":\"x\"}"))
                .containsExactly("productId -> m_product", "clientId -> m_client");
    }

    @Test
    @DisplayName("A field that only goes into a value the find is given, rather than as it is, needs no row")
    void needsNoRowForAFieldOnlyPartOfTheKey() {
        assertThat(tablesFor("{\"productId\":1,\"clientId\":2,\"day\":\"2024-05-01\"}"))
                .containsExactly("productId -> m_product", "clientId -> m_client");
    }

    @Test
    @DisplayName("A state needed only for a body that asks for something is needed only when the body asks for it")
    void needsAStateOnlyWhenTheBodyAsksForIt() {
        assertAll(
                () -> assertThat(of("{\"productId\":1,\"clientId\":2}").get(0).getState()).isEmpty(),
                () -> assertThat(of("{\"productId\":1,\"clientId\":2,\"tranche\":true}").get(0).getState())
                        .containsExactly("allowsTranche is true"));
    }

    @Test
    @DisplayName("A field of an object the row holds is that object's state, not the row's")
    void leavesOutTheStateOfWhatTheRowHolds() {
        assertThat(of("{\"productId\":1,\"clientId\":2}").get(0).getState()).isEmpty();
    }

    @Test
    @DisplayName("A value of the row one site needs one way and another site the other way is not a state of its own")
    void leavesOutAValueNeededBothWays() {
        assertThat(of("{\"productId\":1,\"clientId\":2}").get(1).getState())
                .noneMatch(state -> state.startsWith("vip"));
    }

    @Test
    @DisplayName("A field checked only when it is sent need not be sent, so its row is not taken as made")
    @SuppressWarnings("unchecked")
    void makesNoRowForAFieldCheckedOnlyWhenSent() {
        final String body = "{\"clientId\":2,\"groupId\":3}";
        final List<PathTo> paths = WalkFixtures.walker()
                .paths(Type.getInternalName(Join.class), "create", "(Ljava/lang/String;)Ljava/util/List;");
        assertThat(new Prerequisites(new DbRows(WalkFixtures::walker), Evaluations.mayHold(body))
                .made(paths, (Map<String, Object>) JsonText.parseKeepingWholeNumbers(body))
                .fields())
                .containsExactly("clientId");
    }

    @Test
    @DisplayName("A field the body leaves out needs no row, and one it sends does")
    void needsRowsOnlyForFieldsSent() {
        assertThat(tablesFor("{\"productId\":1,\"clientId\":2,\"groupId\":3}"))
                .containsExactly("productId -> m_product", "clientId -> m_client", "groupId -> m_group");
    }

    @Test
    @DisplayName("A method a site's condition calls on the row found gives the state the row must be in")
    void readsTheRowsStateFromTheMethodsCalledOnIt() {
        final Prerequisite client = of("{\"productId\":1,\"clientId\":2}").get(1);
        assertAll(
                () -> assertThat(client.getState()).containsExactly("isNotActive() is false", "closedBy is null"),
                () -> assertThat(of("{\"productId\":1,\"clientId\":2}").get(0).getState()).isEmpty());
    }

    @Test
    @DisplayName("A method or field read comparing a row's field with a constant or null gives a state with its column")
    void namesTheColumnAndValueTheStateNeeds() {
        final Map<String, Object> columns = of("{\"productId\":1,\"clientId\":2}").get(1).getColumns();
        assertAll(
                () -> assertThat(columns).containsEntry("status_enum", 300),
                () -> assertThat(columns).containsEntry("closedBy", null));
    }

    private static List<String> tablesFor(final String body) {
        return of(body).stream()
                .map(p -> p.getField() + " -> " + p.getTable())
                .collect(Collectors.toList());
    }

    @SuppressWarnings("unchecked")
    private static List<Prerequisite> of(final String body) {
        return new Prerequisites(new DbRows(WalkFixtures::walker), Evaluations.mayHold(body))
                .of(PATHS, (Map<String, Object>) JsonText.parseKeepingWholeNumbers(body));
    }
}
