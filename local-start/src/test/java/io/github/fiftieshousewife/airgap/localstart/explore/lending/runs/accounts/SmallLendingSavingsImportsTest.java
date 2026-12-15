package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.OneCreate;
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
        final OneCreate made = OneCreate.run(folder, "POST /api/savingsimports");

        assertThat(made).extracting(OneCreate::getStep, OneCreate::getTries).containsExactly(Next.Step.SUCCEEDED, 2L);
    }
}
