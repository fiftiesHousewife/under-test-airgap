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

// A create whose percentage the database keeps in a column of five digits, two after the point: the marker number
// sent first is too long for it, and the 403 quotes the database's message, so the field is sent a value that fits
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingProvisioningCriteriaTest {

    @Test
    void sendsAValueThatFitsTheColumnTheDatabaseSaidTheValueWasTooLongFor(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        assertThat(CreatesOnLending.run(lending, folder).get("POST /api/provisioningcriteria"))
                .as("the tries: %s", lending.served()).extracting(Next::getStep).isEqualTo(Next.Step.MADE);
    }
}
