package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create that reads the logged-in user's office by the name the login's token gives, which no row of the users'
// table holds until the explorer makes one, its office joined from the offices the baseline holds
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingVisitsTest {

    @Test
    void makesARowForTheLoggedInUserSoAVisitIsRecordedAtTheUsersOffice(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        assertThat(CreatesOnLending.run(lending, folder).get("POST /api/client-visits"))
                .as("the tries: %s", lending.served()).extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED);
    }
}
