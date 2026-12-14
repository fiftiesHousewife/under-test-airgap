package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.CreatesOnLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.OneCreate;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create whose document gives its fields a minimum, a maximum, an exclusive minimum and a maximum length, and no
// example: the first try's values fit each, so it fails only on the day of the month it recurs on, which the error
// says the pattern sent beside it can't read; the next try sends the run's day in that pattern, and is made
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingInstructionsTest {

    @Test
    void sendsAFirstTryThatFitsTheDocumentsLimits(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        CreatesOnLending.run(lending, folder);

        assertThat(OneCreate.untilMade(lending.served(), "/api/standinginstructions")).as("the tries")
                .hasSize(2).satisfies(tries -> assertThat(tries.get(0)).contains("month-day.invalid")
                        .doesNotContain("range", "positive", "name.size"),
                        tries -> assertThat(tries.get(1)).startsWith("200"));
    }
}
