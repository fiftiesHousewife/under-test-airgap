package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

// A date range a failure states, and a date a validator says must be in the future or the past
class GivenDatesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    @Test
    void givesTheFieldItsWordsNameTheDayHalfwayThroughTheRange() {
        final Map<String, String> sent = sent("dateOfBirth", "2026-12-13");

        assertThat(GivenDates.of("{\"status\":400,\"userMessage\":\"Date of birth must be between 1916-12-13 and"
                + " 2010-12-13\"}", sent, TODAY)).containsExactly(Map.entry("dateOfBirth", "1963-12-13"));
    }

    @Test
    void givesAFieldThatMustBeInTheFutureAWeekAfterTheRunKeepingItsTimeOfDay() {
        final Map<String, String> sent = sent("appointmentDefaults.startTime", "2018-12-31T14:00");
        sent.put("appointments.startTime", "2018-12-31T14:00");

        assertThat(GivenDates.of("createAppointments.appointments.appointmentDefaults.startTime: must be a future"
                + " date", sent, TODAY)).containsExactly(Map.entry("appointmentDefaults.startTime",
                "2026-12-20T14:00"));
    }

    @Test
    void givesAFieldThatMustBeInThePastAWeekBeforeTheRunInItsPattern() {
        assertThat(GivenDates.of("visit.date: must be in the past", sent("visit.date", "20 December 2026"), TODAY))
                .containsExactly(Map.entry("visit.date", "06 December 2026"));
    }

    private static Map<String, String> sent(final String field, final String value) {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put(field, value);
        return sent;
    }
}
