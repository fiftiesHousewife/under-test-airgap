package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.Lend;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.rows.LendRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.WalkFixtures;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.Type;

class RowsTakenAsMadeTest {

    private static final String OWNER = Type.getInternalName(Lend.class);
    private static final String CREATE = "(Ljava/lang/String;)Ljava/util/List;";
    private static final String START = "{\"productId\":1,\"clientId\":2,\"externalId\":\"x\",\"day\":\"2024-05-01\"}";

    @Test
    @DisplayName("On an empty database the solve keeps the fields whose rows it takes as made, and says which they are"
            + " and the site each is sent for")
    void keepsTheFieldsOfRowsTakenAsMade() throws ReflectiveOperationException, IOException {
        final ByteArrayOutputStream text = new ByteArrayOutputStream();
        final Solve solve = solve(new PrintStream(text, true, "UTF-8"));
        final List<PathTo> all = solve.walker.paths(OWNER, "create", CREATE);
        solve.solving.solveWithRowsMade(all);
        assertAll(
                () -> assertThat(solve.body).containsKeys("productId", "clientId"),
                () -> assertThat(new String(text.toByteArray(), StandardCharsets.UTF_8))
                        .contains("taken as made: productId -> m_product, sent for Lend.",
                                "taken as made: clientId -> m_client, sent for Lend."));
    }

    @Test
    @DisplayName("A row needed only for a field the solve then leaves out is no longer made, nor the field kept")
    void dropsARowTheBodyChosenNoLongerNeeds() throws ReflectiveOperationException {
        final Solve solve = solve(Sessions.DISCARDED,
                "{\"productId\":1,\"clientId\":2,\"externalId\":\"x\",\"day\":\"2024-05-01\",\"charges\":[1],"
                        + "\"linkId\":5}");
        solve.solving.solveWithRowsMade(solve.walker.paths(OWNER, "create", CREATE));
        assertAll(
                () -> assertThat(solve.body).containsKeys("productId", "clientId"),
                () -> assertThat(solve.body).doesNotContainKeys("charges", "linkId"),
                () -> assertThat(solve.made.fields()).containsExactly("productId", "clientId"));
    }

    @Test
    @DisplayName("A row taken as made, read through a find merged with none, leaves the sites that read it undecided")
    void leavesUndecidedASiteReadingARowTakenAsMade() throws ReflectiveOperationException, IOException {
        final ByteArrayOutputStream text = new ByteArrayOutputStream();
        final Solve solve = solve(new PrintStream(text, true, "UTF-8"));
        solve.solving.solveWithRowsMade(solve.walker.paths(OWNER, "create", CREATE));
        assertThat(new String(text.toByteArray(), StandardCharsets.UTF_8)).doesNotContain("stuck: ")
                .doesNotContain("date.on.holiday");
    }

    @Test
    @DisplayName("On an empty database, with no rows made, the solve changes the fields whose rows are missing")
    void worksRoundMissingRowsOtherwise() throws ReflectiveOperationException {
        final Solve solve = solve(Sessions.DISCARDED);
        solve.solving.solve(solve.walker.paths(OWNER, "create", CREATE));
        assertThat(solve.body).isNotEqualTo(JsonText.parseKeepingWholeNumbers(START));
    }

    @SuppressWarnings("unchecked")
    private static Solve solve(final PrintStream out) throws ReflectiveOperationException {
        return solve(out, START);
    }

    @SuppressWarnings("unchecked")
    private static Solve solve(final PrintStream out, final String start) throws ReflectiveOperationException {
        final HandlerCall call = HandlerCall.builder()
                .app(RowsTakenAsMadeTest.class.getClassLoader())
                .self(emptyLend())
                .realArgs(Collections.singletonMap(1, start))
                .build();
        final Solve solve = new Solve(new InAppSolver(WalkFixtures.walker()), call, out);
        solve.forgetEarlierSolves();
        solve.bodyAt = solve.bodySlot(OWNER, "create", CREATE);
        solve.body = (Map<String, Object>) JsonText.parseKeepingWholeNumbers(start);
        return solve;
    }

    private static Lend emptyLend() throws ReflectiveOperationException {
        final LendRows.ClientWrapper clients = new LendRows.ClientWrapper();
        InAppSolves.set(clients, "repository", empty(LendRows.ClientRepository.class));
        final LendRows.Repositories others = new LendRows.Repositories();
        InAppSolves.set(others, "groups", empty(LendRows.GroupRepository.class));
        InAppSolves.set(others, "holidays", empty(LendRows.HolidayRepository.class));
        InAppSolves.set(others, "calendars", empty(LendRows.CalendarRepository.class));
        InAppSolves.set(others, "links", empty(LendRows.LinkRepository.class));
        return new Lend(empty(LendRows.ProductRepository.class), clients, others);
    }

    private static <T> T empty(final Class<T> repository) {
        return repository.cast(Proxy.newProxyInstance(repository.getClassLoader(), new Class<?>[] {repository},
                (ignoredProxy, method, ignoredArgs) -> List.class.equals(method.getReturnType())
                        ? Collections.emptyList() : Optional.empty()));
    }
}
