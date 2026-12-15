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

// A create whose document gives no fields, whose date the application reads with a pattern and a locale only its
// errors name: each is sent the example the document gives its name elsewhere, so the date is read
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingOfficeTransactionsTest {

    @Test
    void sendsTheFormatAndLocaleADateNeedsTheExamplesTheDocumentGivesThemElsewhere(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        assertThat(CreatesOnLending.run(lending, folder).get("POST /api/officetransactions"))
                .as("the tries: %s", lending.served()).extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED);
    }
}
