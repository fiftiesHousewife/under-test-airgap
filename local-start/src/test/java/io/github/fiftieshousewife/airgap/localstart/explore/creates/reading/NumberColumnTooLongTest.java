package io.github.fiftieshousewife.airgap.localstart.explore.creates.reading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;

// A number column's size is its digits: a marker too long for it is a number to send plainly, not text to cut, as an
// INSERT of a percentage into a column of five digits, two after the point, showed
class NumberColumnTooLongTest {

    @Test
    void readsATracedNumberTooLongForANumberColumnAsOutOfItsRangeAndNotToBeCut() throws IOException {
        final List<Table> tables = Collections.singletonList(new Table("m_provisioning_criteria_definition",
                Collections.singletonList(Column.builder().name("provision_percentage").type("DECIMAL").size(5)
                        .build()), Collections.emptyList()));
        final TryOutcome outcome;
        try (InputStream lines = NumberColumnTooLongTest.class.getResourceAsStream("percentage-too-long.jsonl")) {
            outcome = new TryReading(tables).of(TrySent.builder().status(403).text("")
                    .lines(new String(lines.readAllBytes(), StandardCharsets.UTF_8)).build(),
                    Arrays.asList("3278081", "7178917"));
        }

        assertAll(
                () -> assertThat(outcome.getOverflows()).containsExactly("3278081"),
                () -> assertThat(outcome.getTooLong()).isEmpty());
    }
}
