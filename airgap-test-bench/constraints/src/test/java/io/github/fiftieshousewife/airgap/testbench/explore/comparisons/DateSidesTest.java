package io.github.fiftieshousewife.airgap.testbench.explore.comparisons;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class DateSidesTest {

    @Test
    @DisplayName("A day sent before the date it was compared with is followed by the day after that date")
    void sendsTheDayAfterForADaySentBefore() {
        assertThat(Taken.of(new Comparison("isBefore", "OPENED", List.of("2025-12-16", "2026-01-01"), List.of()),
                "2025-12-16")).containsExactly("2026-01-02");
    }

    @Test
    @DisplayName("A day sent after the date it was compared with is followed by the day before that date")
    void sendsTheDayBeforeForADaySentAfter() {
        assertThat(Taken.of(new Comparison("isAfter", null, List.of("2026-12-16T00:00:00Z", "2026-12-01"),
                List.of()), "2026-12-16")).containsExactly("2026-11-30");
    }

    @Test
    @DisplayName("The same day, or a sent text that is no ISO day, is followed by the days on both sides")
    void sendsBothSidesForTheSameDayOrAnUnreadDay() {
        assertThat(Taken.of(new Comparison("compareTo", null, List.of("2026-12-16", "2026-12-16"), List.of()),
                "16 December 2026")).containsExactly("2026-12-17", "2026-12-15");
    }
}
