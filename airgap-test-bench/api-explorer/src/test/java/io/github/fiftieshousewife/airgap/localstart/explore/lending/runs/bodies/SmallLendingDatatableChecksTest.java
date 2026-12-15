package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs.bodies;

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

// A create whose lookup is over several tables and writes the looked-up column without its table, in a correlated
// subquery: the row it needs, which no create makes, is made with SQL in the table the schema gives that column
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingDatatableChecksTest {

    @Test
    void makesTheRowALookupOverSeveralTablesNeedsInTheTableThatHoldsItsColumn(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/entityDatatableChecks");

        assertThat(ended).as("ended with %s; the tries: %s", ended.getText(), lending.served())
                .extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED);
    }
}
