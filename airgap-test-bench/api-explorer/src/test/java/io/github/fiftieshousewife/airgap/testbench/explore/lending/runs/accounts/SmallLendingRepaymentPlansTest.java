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

@DisplayName("A create whose code supports fewer fields than the document lists, and whose validator holds checks the"
        + " document leaves out, its 400s naming no field")
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingRepaymentPlansTest {

    @Test
    @DisplayName("Leaves out the field the code doesn't support, then fits each field to its validator's checks")
    void leavesOutTheFieldTheCodeDoesNotSupportThenFitsEveryFieldToItsValidatorsChecks(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final OneCreate made = OneCreate.run(folder, "POST /api/repaymentplans");

        assertThat(made).as("%s", made)
                .extracting(OneCreate::getStep, OneCreate::getTries)
                .containsExactly(Next.Step.SUCCEEDED, 3L);
    }
}
