package io.github.fiftieshousewife.airgap.localstart.explore.dates;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A date near the day a behaviour was found is kept relative to it, and read back as the date as far from the day it
// is replayed, so a form's "tomorrow", found one day, is still tomorrow the next; any other value is kept as it is.
class RelativeDatesTest {

    private static RelativeDates on(final String day) {
        return new RelativeDates(Clock.fixed(Instant.parse(day + "T12:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void keepsADateNearTodayRelativeToItAndReadsItBackOnAnotherDay() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("visit", "2026-12-04");
        sent.put("yesterday", "2026-12-02");
        sent.put("today", "2026-12-03");
        sent.put("born", "2000-01-01");
        sent.put("name", "airgap");
        final Map<String, String> kept = on("2026-12-03").written(sent);
        assertAll(
                () -> assertThat(kept).containsValues("{today+1}", "{today-1}", "{today}", "2000-01-01", "airgap"),
                () -> assertThat(on("2026-12-04").read(kept)).containsEntry("visit", "2026-12-05")
                        .containsEntry("yesterday", "2026-12-03").containsEntry("born", "2000-01-01")
                        .containsEntry("name", "airgap"));
    }
}
