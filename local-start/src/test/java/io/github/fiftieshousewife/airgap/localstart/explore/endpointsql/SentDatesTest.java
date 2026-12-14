package io.github.fiftieshousewife.airgap.localstart.explore.endpointsql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

// A request holding a date pattern has each of its dates written in that pattern; a date with a time, a day that may
// be either of two, and a value that isn't a date stay as they are
class SentDatesTest {

    @Test
    void writesEachDateInThePatternTheRequestSends() {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("startDate", "2025-01-28");
        values.put("dateFormat", "dd MMMM yyyy");
        values.put("locale", "en");
        values.put("dueOn", "04/03/2009");
        values.put("sentAt", "2030-01-01T00:00:00Z");
        SentDates.inSentPattern(values);
        assertThat(values).containsExactly(Map.entry("startDate", "28 January 2025"),
                Map.entry("dateFormat", "dd MMMM yyyy"), Map.entry("locale", "en"), Map.entry("dueOn", "04/03/2009"),
                Map.entry("sentAt", "2030-01-01T00:00:00Z"));
    }

    @Test
    void leavesTheDateOfAFieldKeptAsItIs() {
        final Map<String, String> values = new LinkedHashMap<>();
        values.put("loanFromDate", "2025-01-28");
        values.put("loanToDate", "2025-01-28");
        values.put("dateFormat", "dd MMMM yyyy");
        SentDates.inSentPattern(values, Set.of("loanFromDate"));
        assertThat(values).containsExactly(Map.entry("loanFromDate", "2025-01-28"),
                Map.entry("loanToDate", "28 January 2025"), Map.entry("dateFormat", "dd MMMM yyyy"));
    }
}
