package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.CreatesOnLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create whose product is checked to exist by its id, then read by its id and a type: the row met by the first
// lookup fails the second, so the field is sent a row that meets both
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingTermDepositsTest {

    @Test
    void sendsARowThatMeetsTheStricterOfTwoLookupsOfTheSameValue(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/termdeposits");

        assertThat(ended).as("%s after the tries: %s", ended, lending.served()).extracting(Next::getStep)
                .isEqualTo(Next.Step.SUCCEEDED);
    }
}
