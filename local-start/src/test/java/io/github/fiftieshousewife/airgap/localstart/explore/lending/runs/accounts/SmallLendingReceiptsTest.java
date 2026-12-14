package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertAll;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.CreatesOnLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create whose every try writes a row to the record of requests, which the payments' create alone made rows in, and
// reads it back by its id, with no generated key recorded: the row read holds what the try's INSERT bound, so it is
// the try's own and isn't sent the payments' commands
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingReceiptsTest {

    private static final Pattern PAYMENT_COMMAND = Pattern.compile("\\d{3} /api/payments/\\d+ .*");

    @Test
    void sendsNoCommandToTheRowATryWroteAndReadBack(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();
        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/receipts");

        assertAll(() -> assertThat(ended).as("the tries: %s", lending.served()).extracting(Next::getStep)
                .isEqualTo(Next.Step.MADE), () -> assertThat(lending.served())
                .filteredOn(served -> PAYMENT_COMMAND.matcher(served).matches()).isEmpty());
    }
}
