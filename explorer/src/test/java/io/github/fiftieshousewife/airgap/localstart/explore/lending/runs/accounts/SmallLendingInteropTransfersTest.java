package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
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

// A create whose two currencies are each looked up by the code sent, by a column of three characters no foreign key
// refers to, and used unchecked: a code no row holds is a 500 whose exception names the local, not a field, and the
// lookup that found nothing is the cause, not the account read before it: each currency is sent a code a row holds,
// and no command is sent to the account
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingInteropTransfersTest {

    private static final int TRIES = 4;

    @Test
    void sendsAValueARowHoldsForALookupThatFoundNothingBeforeAServerError(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/interoperation/transfers");

        assertAll(() -> assertThat(ended).as("%s after the tries: %s", ended, lending.served())
                .extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED), () -> assertThat(OneCreate.untilMade(
                        lending.served(), "/api/interoperation/transfers")).hasSize(TRIES));
    }
}
