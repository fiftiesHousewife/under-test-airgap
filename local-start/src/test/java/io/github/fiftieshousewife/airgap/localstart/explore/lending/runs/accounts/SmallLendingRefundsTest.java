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

// A create whose ids are parsed as numbers, so each is sent 1, and whose loan lookup by 1 finds none: a lookup by a
// value several number fields share gives one of them a number marker, the next try's SQL shows which field the
// lookup follows, and that field asks for a loan
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingRefundsTest {

    @Test
    void findsWhichOfTheFieldsSending1TheLoanLookupFollowsAndAsksForALoan(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/accounttransfers/refundByTransfer");
        assertAll(
                () -> assertThat(lending.served()).anyMatch(served -> served.startsWith(
                        "404 /api/accounttransfers/refundByTransfer ")),
                () -> assertThat(ended).as("the tries: %s", lending.served()).extracting(Next::getStep)
                        .isEqualTo(Next.Step.SUCCEEDED));
    }
}
