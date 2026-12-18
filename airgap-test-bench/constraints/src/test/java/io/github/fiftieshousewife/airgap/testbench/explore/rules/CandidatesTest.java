package io.github.fiftieshousewife.airgap.testbench.explore.rules;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.request.FieldPath;
import io.github.fiftieshousewife.airgap.testbench.explore.request.RequestValues;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("A field's values offered weigh its closed set, values to try, values refused and the value held")
class CandidatesTest {

    private static final FieldPath KIND = FieldPath.of("loan.kind");

    private static Rule rule(final String keyword, final RuleSource evidence, final String... values) {
        return Rule.builder().fieldPath(KIND).keyword(keyword).values(List.of(values)).source(evidence).readAt("")
                .build();
    }

    private static List<String> candidates(final String held, final Rule... rules) {
        final CreateRequestRules model = new CreateRequestRules();
        model.add(List.of(rules));
        return model.candidates(KIND, held == null ? RequestValues.none() : RequestValues.none().with(KIND, held));
    }

    @Test
    @DisplayName("A value refused is left out of the values to try")
    void leavesOutAValueRefused() {
        assertThat(candidates("5", rule("examples", RuleSource.COMPARISON, "0", "2"),
                rule("not", RuleSource.BYTECODE, "0"))).containsExactly("2");
    }

    @Test
    @DisplayName("Values refused by two sources of equal rank are all left out")
    void leavesOutTheValuesEverySourceOfEqualRankRefuses() {
        assertThat(candidates("5", rule("examples", RuleSource.COMPARISON, "0", "2", "3"),
                rule("not", RuleSource.BYTECODE, "0"), rule("not", RuleSource.COMPARISON, "3"))).containsExactly("2");
    }

    @Test
    @DisplayName("A whole number held that the code refuses, with nothing else to send, is sent the next not refused")
    void sendsTheNextWholeNumberNotRefused() {
        assertThat(candidates("0", rule("not", RuleSource.BYTECODE, "0", "1"))).containsExactly("2");
    }

    @Test
    @DisplayName("A true held that the code refuses, with nothing else to send, is sent false")
    void sendsTheOtherBoolean() {
        assertThat(candidates("true", rule("not", RuleSource.BYTECODE, "true"))).containsExactly("false");
    }

    @Test
    @DisplayName("A text held that the code refuses, with nothing else to send, is offered nothing")
    void offersNothingInPlaceOfARefusedText() {
        assertThat(candidates("LOAN", rule("not", RuleSource.BYTECODE, "LOAN"))).isEmpty();
    }

    @Test
    @DisplayName("A value the code refuses that isn't the one held offers nothing next to it")
    void offersNothingNextToAValueRefusedButNotHeld() {
        assertThat(candidates("7", rule("not", RuleSource.BYTECODE, "0"))).isEmpty();
    }

    @Test
    @DisplayName("A value held inside the code's closed set stays among the values offered")
    void keepsAHeldValueTheClosedSetHolds() {
        assertThat(candidates("A", rule("enum", RuleSource.COMPARISON, "A", "B"))).containsExactly("A", "B");
    }

    @Test
    @DisplayName("A value to try held outside a closed set from the API document stays: the document didn't refuse it")
    void keepsAHeldValueADocumentsSetLeavesOut() {
        assertThat(candidates("X", rule("enum", RuleSource.API_DOCUMENT, "A", "B"),
                rule("examples", RuleSource.API_DOCUMENT, "X"))).containsExactly("A", "B", "X");
    }

    @Test
    @DisplayName("A body that holds no value for the field is offered the closed set and the values to try")
    void offersEverythingWhenNothingIsHeld() {
        assertThat(candidates(null, rule("enum", RuleSource.COMPARISON, "A"),
                rule("examples", RuleSource.COMPARISON, "B"))).containsExactly("A", "B");
    }

    @Test
    @DisplayName("A field the body holds no value for, with values refused and nothing else, is offered nothing")
    void offersNothingWhenNothingIsHeldAndValuesAreRefused() {
        assertThat(candidates(null, rule("not", RuleSource.BYTECODE, "0"))).isEmpty();
    }
}
