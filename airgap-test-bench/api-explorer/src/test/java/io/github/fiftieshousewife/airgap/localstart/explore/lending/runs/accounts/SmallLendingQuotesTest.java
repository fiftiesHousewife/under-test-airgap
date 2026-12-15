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

// A create with two fields of the same enum, so the first constant of each is the same value: each is sent a constant
// the document lists, not a marker, and the create is made
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingQuotesTest {

    @Test
    void sendsEachEnumFieldAConstantWhenTwoShareTheirFirst(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        assertThat(CreatesOnLending.run(lending, folder).get("POST /api/interoperation/quotes"))
                .as("the tries: %s", lending.served()).extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED);
    }
}
