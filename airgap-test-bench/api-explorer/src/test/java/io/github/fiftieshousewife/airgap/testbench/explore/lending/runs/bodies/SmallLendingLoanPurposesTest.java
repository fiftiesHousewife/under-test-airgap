package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.bodies;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.SmallLending;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.CreatesOnLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create whose code takes only values from a closed set no document, column or message shows: its 400 meets no
// exception, so only the comparison the code made on the sent value shows the set, and the field is sent one of them
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingLoanPurposesTest {

    @Test
    void sendsAValueTheCodeComparedTheFieldWithAfterAFailureWithNoException(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        assertThat(CreatesOnLending.run(lending, folder).get("POST /api/loanpurposes"))
                .as("the tries: %s", lending.served()).extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED);
    }
}
