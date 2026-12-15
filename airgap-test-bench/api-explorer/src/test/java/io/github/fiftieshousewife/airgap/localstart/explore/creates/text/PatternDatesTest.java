package io.github.fiftieshousewife.airgap.localstart.explore.creates.text;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PatternDatesTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 13);

    @Test
    void writesTheRunsDateInThePatternAnotherFieldSentForTheFieldTheFailureNames() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("transactionDate", "agh37o");
        sent.put("dateFormat", "dd MMMM yyyy");
        final String invalid = "The parameter `transactionDate` is invalid based on the dateFormat: `dd MMMM yyyy`.";

        assertAll(
                () -> assertThat(PatternDates.of(invalid, sent, TODAY))
                        .containsExactly(Map.entry("transactionDate", "13 December 2026")),
                () -> assertThat(PatternDates.of("The parameter `transactionDate` is mandatory.", sent, TODAY))
                        .isEmpty(),
                () -> assertThat(PatternDates.of(invalid, Map.of("transactionDate", "13 December 2026",
                        "dateFormat", "dd MMMM yyyy"), TODAY)).isEmpty());
    }

    @Test
    void writesTheRunsDayAndMonthInThePatternTheFailureNamesByItsField() {
        final Map<String, String> sent = new LinkedHashMap<>();
        sent.put("recurrenceOnMonthDay", "20 December 2026");
        sent.put("monthDayFormat", "dd MMMM");
        sent.put("locale", "en");
        sent.put("validFrom", "20 December 2026");
        final String invalid = "The parameter 'recurrenceOnMonthDay' is not a valid month and day for the given"
                + " 'monthDayFormat' and 'locale'";
        final String withAnother = String.format(Locale.ROOT, "{\"errors\": [{\"developerMessage\": \"%s\"},"
                + " {\"developerMessage\": \"The parameter 'validFrom' is mandatory and must be a valid date\"}]}",
                invalid);

        assertAll(
                () -> assertThat(PatternDates.of(invalid, sent, TODAY))
                        .containsExactly(Map.entry("recurrenceOnMonthDay", "13 December")),
                () -> assertThat(PatternDates.of(withAnother, sent, TODAY))
                        .containsExactly(Map.entry("recurrenceOnMonthDay", "13 December")));
    }
}
