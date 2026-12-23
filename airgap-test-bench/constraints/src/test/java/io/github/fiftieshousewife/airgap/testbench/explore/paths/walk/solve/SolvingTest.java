package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.DaysOfMonth;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Mappings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Ordered;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.Repaying;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Ruled;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.fixture.statics.Supported;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SolvingTest {

    @Test
    @DisplayName("Each fixture's body and the log of its rounds are those the spike chose")
    void choosesTheBodiesTheSpikeChose() throws ReflectiveOperationException, IOException {
        assertThat(dump()).isEqualTo(expected());
    }

    @Test
    @DisplayName("A solve allowed no rounds keeps the body as given, so its report explains that body")
    void keepsTheBodyGivenWithNoRounds() {
        assertThat(InAppSolves.solved(new Ordered(), "create",
                        "{\"a\":1,\"b\":0,\"c\":0,\"__airgapSolve\":{\"rounds\":\"0\"}}"))
                .contains("\"a\":1,\"b\":0,\"c\":0")
                .doesNotContain("round 0");
    }

    @Test
    @DisplayName("A member the handler doesn't support is left out")
    void leavesOutAnUnsupportedMember() {
        assertThat(InAppSolves.solved(new Supported(), "create", "{\"name\":\"x\",\"other\":1}"))
                .startsWith("== Supported -> {\"name\":\"x\"}");
    }

    @Test
    @DisplayName("A row the handler looks up is chosen from those its repository holds")
    void choosesAnIdTheRepositoryHolds() throws ReflectiveOperationException {
        assertThat(InAppSolves.solved(InAppSolves.loans(), "create", "{\"clientId\":9,\"submittedOn\":1}"))
                .contains("set clientId = 3");
    }

    @Test
    @DisplayName("A date compared with a row's date is set to that date")
    void setsADateToTheOneItIsComparedWith() throws ReflectiveOperationException {
        assertThat(InAppSolves.solved(InAppSolves.dated(), "create",
                        "{\"clientId\":2,\"submittedOnDate\":\"01 January 2024\",\"dateFormat\":\"dd MMMM yyyy\"}"))
                .contains("\"submittedOnDate\":\"10 March 2024\"");
    }

    @Test
    @DisplayName("A field whose value fires a check is left out when nothing requires it")
    void leavesOutAFieldNothingRequires() {
        assertThat(InAppSolves.solved(new Ordered(), "create", "{\"a\":1,\"b\":0,\"c\":0}"))
                .startsWith("== Ordered -> {\"c\":0}");
    }

    @Test
    @DisplayName("A switch on an enum read from the body is decided, and the case that looks up a row is left")
    void decidesASwitchOnAnEnumTheBodyChooses() {
        assertThat(InAppSolves.solved(new Ruled(), "create",
                        "{\"accountingRule\":2,\"fundMappings\":[{\"reasonId\":1}]}"))
                .startsWith("== Ruled -> {\"accountingRule\":1");
    }

    @Test
    @DisplayName("A list of the items of the body's array, checked one by one, is left out when its check fires")
    void leavesOutAListWhoseItemsFailACheck() {
        assertThat(InAppSolves.solved(new Mappings(new Mappings.Helper(ignoredId -> null)), "create",
                        "{\"reasonMappings\":[{\"reasonId\":1,\"accountId\":2}]}"))
                .startsWith("== Mappings -> {}");
    }

    @Test
    @DisplayName("A field compared by equals with a constant is set to that constant")
    void setsAFieldToTheConstantItEquals() {
        assertThat(InAppSolves.solved(new Repaying(), "create", "{\"dayOfMonth\":10,\"frequency\":2}"))
                .startsWith("== Repaying -> {\"dayOfMonth\":10,\"frequency\":6}");
    }

    @Test
    @DisplayName("A field left out with another that a check needs it sent with is left out together with it")
    void leavesOutTwoFieldsTogetherWhereOneNeedsTheOther() {
        assertThat(InAppSolves.solved(new DaysOfMonth(), "create",
                        "{\"first\":10,\"second\":25,\"frequency\":2,\"term\":2}"))
                .startsWith("== DaysOfMonth -> {\"frequency\":2,\"term\":2}");
    }

    static String dump() throws ReflectiveOperationException {
        return InAppSolves.cases().stream()
                .map(c -> InAppSolves.solved(c[0], (String) c[1], (String) c[2]))
                .collect(Collectors.joining());
    }

    private static String expected() throws IOException {
        try (InputStream in = SolvingTest.class.getResourceAsStream("fixture-solves.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
