package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SameAsRulesTest {

    @Test
    @DisplayName("A field that must equal another is offered the other's value, and meets the rule only with it")
    void offersTheValueOfTheFieldItMustEqual() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(Rule.builder().path("repeatPassword").keyword("sameAs").value("password")
                .evidence(Evidence.COMPARISON).build()));
        final Map<String, String> body = Map.of("password", "agk2xp", "repeatPassword", "agq9ws");
        assertAll(
                () -> assertThat(rules.candidates("repeatPassword", body)).containsExactly("agk2xp"),
                () -> assertThat(rules.deciding("repeatPassword", body).stream()
                        .map(rule -> MeetsAll.judged(rule, body)))
                        .containsExactly(Optional.of(false)));
    }

    private static Rule sameAs(final String path, final String other) {
        return Rule.builder().path(path).keyword("sameAs").value(other).evidence(Evidence.BYTECODE).where("a").build();
    }

    private static CreateRules equalOrClosed() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(sameAs("a", "b"), Rule.builder().path("a").keyword("enum").values(List.of("p", "q"))
                .evidence(Evidence.BYTECODE).where("a").build()));
        return rules;
    }

    @Test
    @DisplayName("Of two fields each read as equal to the other, the first read decides, so they settle on one value")
    void keepsTheFirstOfTwoEqualitiesTurnedRound() {
        final CreateRules rules = new CreateRules();
        rules.add(List.of(sameAs("a", "b"), sameAs("b", "a")));
        final Map<String, String> body = Map.of("a", "x", "b", "y");
        assertAll(
                () -> assertThat(rules.candidates("a", body)).startsWith("y"),
                () -> assertThat(rules.decided("b", "sameAs", body)).isEmpty());
    }

    @Test
    @DisplayName("A field that must equal another is offered its closed set after the other's value")
    void offersTheClosedSetAfterTheOtherFieldsValue() {
        assertThat(equalOrClosed().candidates("a", Map.of("a", "x", "b", "q"))).containsExactly("q", "p");
    }

    @Test
    @DisplayName("A field that must equal one the body doesn't send is offered its own candidates")
    void offersItsOwnCandidatesWhileTheOtherFieldIsNotSent() {
        assertThat(equalOrClosed().candidates("a", Map.of("a", "x"))).containsExactly("p", "q");
    }
}
