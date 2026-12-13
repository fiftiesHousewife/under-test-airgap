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

// A create that finds a row by a code it is sent, in a column no foreign key refers to, and fails saying none was
// found: the explorer makes a row holding a code and sends that code, as for a password reset's key
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingInvitationsTest {

    @Test
    void makesARowHoldingACodeSoAnInvitationFoundByItsCodeIsAccepted(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        assertThat(CreatesOnLending.run(lending, folder).get("POST /api/invitation-acceptances"))
                .as("the tries: %s", lending.served()).extracting(Next::getStep).isEqualTo(Next.Step.MADE);
    }
}
