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

// A create that reads a savings account another create made, and fails naming no field while the account isn't
// active: the account's own commands under its path, approve and then activate, put it in that state through the API,
// each sent once, and the failed try is sent again after each, until it is made; a failure naming a field the try
// sent is about the body, so no command is sent for it
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingInteropRequestsTest {

    private static final long TRIES = 7;

    @Test
    void putsTheRowItReadInTheStateItNeedsThroughTheRowsOwnCommands(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final OneCreate made = OneCreate.run(folder, "POST /api/interoperation/requests");

        assertThat(made).extracting(OneCreate::getStep, OneCreate::getTries)
                .containsExactly(Next.Step.SUCCEEDED, TRIES);
    }
}
