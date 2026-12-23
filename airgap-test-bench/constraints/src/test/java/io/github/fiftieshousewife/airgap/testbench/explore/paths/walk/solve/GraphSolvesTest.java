package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.JsonBody;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ordered;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Variations;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Counts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Flags;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.commanded.Products;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.CollectedUnsupported;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Ruled;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Supported;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class GraphSolvesTest {

    @Test
    @DisplayName("A body for each case of a switch the body picks, and for each way through the case's own checks")
    void choosesABodyForEachCaseOfASwitch() {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(new Ruled(), "create",
                "{\"accountingRule\":2,\"fundMappings\":[{\"reasonId\":1}]}"))).containsExactly(
                "{\"accountingRule\":1,\"fundMappings\":[{\"reasonId\":1}]}",
                "{\"accountingRule\":2,\"fundMappings\":[{}]}",
                "{\"accountingRule\":2}");
    }

    @Test
    @DisplayName("A field compared with a row's value is set to that value, the row's id taken from the repository")
    void setsAFieldToTheValueOfTheRowItIsComparedWith() throws ReflectiveOperationException {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(SolveFixtures.loans(), "create",
                "{\"clientId\":9,\"submittedOn\":1}"))).containsExactly("{\"clientId\":3,\"submittedOn\":5}");
    }

    @Test
    @DisplayName("Only the keys a check on each key fails are left out")
    void leavesOutOnlyTheKeysTheCheckFails() {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(new Supported(), "create", "{\"name\":\"x\",\"other\":1}")))
                .containsExactly("{\"name\":\"x\"}");
    }

    @Test
    @DisplayName("Two keys in a row a check on each key fails are both left out, each pass named by its key")
    void leavesOutKeysTheCheckFailsInARow() {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(new Supported(), "create",
                "{\"name\":\"x\",\"b\":1,\"c\":2,\"amount\":3}")))
                .containsExactly("{\"name\":\"x\",\"amount\":3}");
    }

    @Test
    @DisplayName("The keys a check on each key collects, to throw for after the loop, are left out")
    void leavesOutTheKeysACheckCollects() {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(new CollectedUnsupported(), "create",
                "{\"name\":\"x\",\"other\":1}")))
                .containsExactly("{\"name\":\"x\"}");
    }

    @Test
    @DisplayName("An item of a list checked one by one is changed to pass, and the list kept")
    void changesAnItemToPassItsCheck() {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(new JsonBody(), "submit",
                "{\"name\":\"x\",\"address\":{\"city\":\"\"},\"lines\":[{\"amount\":500}]}")))
                .containsExactly("{\"name\":\"x\",\"address\":{\"city\":\"x\"},\"lines\":[{\"amount\":100}]}");
    }

    @Test
    @DisplayName("A date parsed with the format the body gives is judged by parsing it in that format")
    void judgesADateByTheFormatTheBodyGives() throws ReflectiveOperationException {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(SolveFixtures.dated(), "create",
                "{\"clientId\":2,\"submittedOnDate\":\"01 January 2024\",\"dateFormat\":\"dd MMMM yyyy\"}")))
                .containsExactly(
                        "{\"clientId\":2,\"submittedOnDate\":\"10 March 2024\",\"dateFormat\":\"dd MMMM yyyy\"}");
    }

    @Test
    @DisplayName("A body for each way past two checks on fields that may be left out or changed")
    void choosesABodyForEachWayPastTwoChecks() {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(new Ordered(), "create", "{\"a\":1,\"b\":0,\"c\":0}")))
                .containsExactly("{\"a\":2,\"b\":2,\"c\":0}", "{\"a\":2,\"b\":1,\"c\":1}");
    }

    @Test
    @DisplayName("Offline, a value kept in a fluent builder's field and a constant compared with a field are judged")
    void judgesABuildersFieldAndAConstantOffline() {
        assertThat(GraphSolves.bodies(GraphSolves.offline(new Products(), "create",
                "{\"fixedLength\":0,\"strategy\":\"other\"}"))).containsExactly(
                "{}", "{\"strategy\":\"other\"}", "{\"fixedLength\":1,\"strategy\":\"advanced-allocation\"}");
    }

    @Test
    @DisplayName("A number checked whole by comparing it as a double and as an int is judged with each conversion")
    void judgesAWholeNumberThroughItsConversions() {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(new Counts(), "create", "{\"count\":\"2\"}")))
                .contains("{\"count\":\"2\"}");
    }

    @Test
    @DisplayName("A value matched against any item of a list, the loop stopping at the match, is judged on each item")
    void judgesAMatchOnAnyItemOfALoop() {
        assertThat(GraphSolves.bodies(GraphSolves.chosen(new Flags(), "create", "{\"flag\":\"false\"}")))
                .contains("{\"flag\":\"false\"}");
    }

    @Test
    @DisplayName("A body is chosen for each side of a gate on the body whose sides meet again before the return")
    void choosesABodyForEachSideOfAGateWhoseSidesMeetAgain() {
        assertThat(GraphSolves.bodies(GraphSolves.offline(new Variations(), "create", "{\"name\":\"a\"}")))
                .containsExactlyInAnyOrder("{\"name\":\"a\"}", "{\"name\":\"a\",\"note\":0}");
    }

    @ParameterizedTest
    @MethodSource("handlers")
    @DisplayName("Each body chosen for a route to the return is one the handler returns on")
    void returnsOnEachBodyChosen(final Object handler, final String name, final String start) {
        assertThat(GraphSolves.sent(handler, name, GraphSolves.chosen(handler, name, start))).isNotEmpty()
                .containsOnly("returned");
    }

    static Stream<Arguments> handlers() throws ReflectiveOperationException {
        return Stream.concat(SolveFixtures.cases()
                .stream()
                .map(Arguments::of), Stream.of(Arguments.of(new Ruled(), "create",
                "{\"accountingRule\":2,\"fundMappings\":[{\"reasonId\":1}]}")));
    }
}
