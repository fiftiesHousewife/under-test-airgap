package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rules;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Const;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TriggerAlternativesTest {

    private static final Condition CHARGES = new Condition(">", new Const("charges"), new Const(0));
    private static final Condition FIXED = new Condition("==", new Const("fixed"), new Const(1));
    private static final Condition LINKED = new Condition("==", new Const("link"), new Const("null"));
    private static final Condition NOT_LINKED = new Condition("!=", new Const("link"), new Const("null"));

    @Test
    @DisplayName("An alternative holding a smaller one is dropped, and the same one is kept once")
    void dropsAnAlternativeHoldingASmallerOne() {
        final List<List<Condition>> alternatives = TriggerAlternatives.of(Arrays.asList(
                Collections.singletonList(CHARGES), Arrays.asList(CHARGES, FIXED), Collections.singletonList(CHARGES)));
        assertThat(alternatives).containsExactly(Collections.singletonList(CHARGES));
    }

    @Test
    @DisplayName("A condition alone as one alternative and its opposite alone as another leave no triggers")
    void keepsNoTriggersWhereAConditionAndItsOppositeEachReachTheCheck() {
        assertThat(TriggerAlternatives.of(Arrays.asList(Collections.singletonList(LINKED), Collections.singletonList(
                NOT_LINKED), Arrays.asList(CHARGES, FIXED)))).isEmpty();
    }

    @Test
    @DisplayName("A path that reaches the check under no condition leaves no triggers, and the opposite comes back as"
            + " the condition it was")
    void keepsNoTriggersWhereAPathNeedsNone() {
        final List<List<Condition>> none = TriggerAlternatives.of(Arrays.asList(
                Collections.singletonList(CHARGES), Collections.emptyList()));
        final List<List<Condition>> opposite = TriggerAlternatives.of(Arrays.asList(
                Collections.singletonList(LINKED), Arrays.asList(NOT_LINKED, FIXED)));
        assertAll(
                () -> assertThat(none).isEmpty(),
                () -> assertThat(opposite).containsExactlyInAnyOrder(Collections.singletonList(LINKED),
                        Arrays.asList(NOT_LINKED, FIXED)));
    }
}
