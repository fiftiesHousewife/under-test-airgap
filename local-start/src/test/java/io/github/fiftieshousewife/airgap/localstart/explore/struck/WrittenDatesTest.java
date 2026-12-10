package io.github.fiftieshousewife.airgap.localstart.explore.struck;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.Collections;
import java.util.function.UnaryOperator;
import org.junit.jupiter.api.Test;

// A field's date is written as the candidate is until its format is struck off, then in the next format; in the format
// a 2xx took once one has; and in a pattern an error quoted for the field over all of them
class WrittenDatesTest {

    private static final UnaryOperator<String> KEY = name -> "POST /holidays " + name;
    private static final String FROM = "POST /holidays fromDate";

    @Test
    void writesADateAsTheResponsesShowedTheFieldTakesIt() {
        final WrittenDates dates = new WrittenDates();
        final String own = dates.written(FROM, "2025-01-28");
        dates.struck(FROM, "2025-01-28");
        final String next = dates.written(FROM, "2025-01-28");
        dates.accepted(Arrays.asList("airgap", "28/01/2025"));
        final String working = dates.written(FROM, "2025-01-28");
        dates.quoted(Collections.singletonMap("fromDate", "yyyyMMdd"), KEY);
        assertThat(Arrays.asList(own, next, working, dates.written(FROM, "2025-01-28"),
                dates.written(FROM, "2025-01-28T10:00:00Z"))).containsExactly("2025-01-28", "28 January 2025",
                "28/01/2025", "20250128", "2025-01-28T10:00:00Z");
    }
}
