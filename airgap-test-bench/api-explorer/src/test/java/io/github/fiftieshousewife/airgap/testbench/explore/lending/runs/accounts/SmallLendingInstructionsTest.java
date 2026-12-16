package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.CreatesOnLending;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.OneCreate;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@DisplayName("A create whose document gives its fields limits and no example, and whose code compares the date it is"
        + " valid from with the scheme's last day, failing with a 400 that names no field")
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingInstructionsTest {

    @Test
    @DisplayName("Fits the document's limits first, sends the run's day in the pattern sent, then the day before the"
            + " date its code compared the run's day with")
    void sendsAFirstTryThatFitsTheDocumentsLimitsThenADayTheCodesDateComparisonTakes(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        CreatesOnLending.run(lending, folder);

        assertThat(OneCreate.untilMade(lending.served(), "/api/standinginstructions")).as("the tries")
                .hasSize(3).satisfies(tries -> assertThat(tries.get(0)).contains("month-day.invalid")
                        .doesNotContain("range", "positive", "name.size"),
                        tries -> assertThat(tries.get(1)).contains("Malformed request"),
                        tries -> assertThat(tries.get(2)).startsWith("200").contains("29 June 2026"));
    }
}
