package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;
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

// A create that saves a row of a table whose rows have commands, reads it back and then fails for a field it lacks:
// the row is the try's own, so no command is sent to it, and the field is added on the second try
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingSavingsImportsTest {

    @Test
    void sendsNoCommandToTheRowTheFailedTryMadeItself(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/savingsimports");

        assertAll(() -> assertThat(ended).as("the tries: %s", lending.served()).extracting(Next::getStep)
                .isEqualTo(Next.Step.MADE), () -> assertThat(lending.served())
                .filteredOn(served -> served.contains(" /api/savingsimports ")).hasSize(2));
    }
}
