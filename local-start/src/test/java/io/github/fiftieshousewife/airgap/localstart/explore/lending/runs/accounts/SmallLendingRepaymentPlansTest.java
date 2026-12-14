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

// A create whose validator's code holds a closed set, a range and a length the document leaves out, its examples
// outside all three, and a field it requires that the document lacks, and whose 400 names no field: the checks read
// from the validator at the exception's frames fit every field, and add the one lacking, on the second try
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingRepaymentPlansTest {

    @Test
    void fitsEveryFieldToTheChecksItsValidatorsCodeMakesAfterTheFirstFailure(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/repaymentplans");

        assertAll(() -> assertThat(ended).as("the tries: %s", lending.served()).extracting(Next::getStep)
                .isEqualTo(Next.Step.MADE), () -> assertThat(lending.served())
                .filteredOn(served -> served.contains(" /api/repaymentplans ")).hasSize(2));
    }
}
