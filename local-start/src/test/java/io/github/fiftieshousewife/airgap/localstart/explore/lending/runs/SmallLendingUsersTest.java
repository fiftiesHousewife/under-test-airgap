package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create whose flag, missing from the document, mails a password through a server the run can't reach: the flag is
// read from the null it was, sent true, and then false, as the connection that failed is the cause, not the address
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingUsersTest {

    @Test
    void sendsTheFlagThatReachedAMailServerFalseAndKeepsTheAddress(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();
        CreatesOnLending.run(lending, folder);

        assertThat(lending.served()).anyMatch(served -> served.startsWith("200 /api/users ")
                && served.contains("\"sendPasswordToEmail\":false") && served.contains("whatever@example.org"));
    }
}
