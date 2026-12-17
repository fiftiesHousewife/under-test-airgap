package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class OrderedSidesTest {

    @Test
    @DisplayName("A day sent before the date it was compared with is followed by the day after that date")
    void sendsTheDayAfterForADaySentBefore() {
        assertThat(Taken.of(new Comparison("isBefore", "OPENED", List.of("2025-12-16", "2026-01-01"), List.of(),
                Outcome.NONE),
                "2025-12-16")).containsExactly("2026-01-02");
    }

    @Test
    @DisplayName("A day sent after the date it was compared with is followed by the day before that date")
    void sendsTheDayBeforeForADaySentAfter() {
        assertThat(Taken.of(new Comparison("isAfter", null, List.of("2026-12-16T00:00:00Z", "2026-12-01"),
                List.of(), Outcome.NONE), "2026-12-16")).containsExactly("2026-11-30");
    }

    @Test
    @DisplayName("The same day, or a sent text that is no ISO day, is followed by the days on both sides")
    void sendsBothSidesForTheSameDayOrAnUnreadDay() {
        assertThat(Taken.of(new Comparison("compareTo", null, List.of("2026-12-16", "2026-12-16"), List.of(),
                Outcome.NONE),
                "16 December 2026")).containsExactly("2026-12-17", "2026-12-15");
    }

    @Test
    @DisplayName("An amount sent equal to the one it was compared with gets a step of its last place each way")
    void sendsTheNextStepPastANumberComparedWith() {
        assertThat(Taken.of(new Comparison("compareTo", "ZERO", List.of("0.00", "0"), List.of(), Outcome.NONE), "0.00"))
                .containsExactly("0.01", "-0.01");
    }

    @Test
    @DisplayName("A number sent under the number it was compared with is followed by the one after it")
    void sendsTheNumberAfterForANumberSentUnder() {
        assertThat(Taken.of(new Comparison("compareTo", null, List.of("3", "18"), List.of(), Outcome.NONE), "3"))
                .containsExactly("19");
    }

    @Test
    @DisplayName("Text ordered with other text is offered that text, as an equal comparison is")
    void offersTheOtherTextForTextOrderedWithIt() {
        assertThat(Taken.of(new Comparison("compareToIgnoreCase", null, List.of("Alpha", "M"), List.of(),
                Outcome.NONE), "Alpha"))
                .containsExactly("M");
    }
}
