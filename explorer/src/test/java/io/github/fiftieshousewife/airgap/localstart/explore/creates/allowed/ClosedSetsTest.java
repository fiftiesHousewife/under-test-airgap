package io.github.fiftieshousewife.airgap.localstart.explore.creates.allowed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

// A field's closed sets meet in their intersection, in the firmest set's order, or fall back to the firmest
class ClosedSetsTest {

    private static final List<String> NONE = List.of();

    @Test
    void keepsTheValuesEverySetHoldsInTheFirmestSetsOrder() {
        assertThat(combined(List.of("LOAN", "SAVINGS", "SHARE"), List.of("SHARE", "LOAN", "CLIENT")))
                .containsExactly("LOAN", "SHARE");
    }

    @Test
    void fallsBackToTheFirmestSetWhenTheSetsHoldNoValueInCommon() {
        assertThat(combined(List.of("1", "2"), List.of("LOAN"))).containsExactly("1", "2");
    }

    @Test
    void passesOverASourceThatGivesNoValues() {
        assertAll(
                () -> assertThat(combined(NONE, List.of("LOAN"))).containsExactly("LOAN"),
                () -> assertThat(combined(List.of("LOAN"), null)).containsExactly("LOAN"),
                () -> assertThat(combined(NONE, NONE)).isEmpty());
    }

    private static List<String> combined(final List<String> firmer, final List<String> weaker) {
        return ClosedSets.combined(Arrays.asList(firmer, weaker));
    }
}
