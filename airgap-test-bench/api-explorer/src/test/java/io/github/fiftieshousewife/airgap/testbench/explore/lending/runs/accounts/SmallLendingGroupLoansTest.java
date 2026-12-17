package io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.accounts;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.testbench.explore.lending.runs.OneCreate;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

@Tag("no-sandbox")
@Timeout(120)
class SmallLendingGroupLoansTest {

    @Test
    @DisplayName("A loan whose optional group must hold its client succeeds, though no create puts a client in a group")
    void makesALoanWhoseGroupMustHoldItsClient(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final OneCreate made = OneCreate.run(folder, "POST /api/loans");

        assertThat(made.getStep()).as("the tries: %s", made.getServed()).isEqualTo(Next.Step.SUCCEEDED);
    }
}
