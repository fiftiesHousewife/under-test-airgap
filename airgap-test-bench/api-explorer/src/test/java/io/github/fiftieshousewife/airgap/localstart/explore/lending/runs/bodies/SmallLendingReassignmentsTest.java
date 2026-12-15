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

// A create whose body the document gives only as text, and whose code reads one field as a list: a try sending
// it text fails inside the read, so the field is sent again as a list of one item
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingReassignmentsTest {

    @Test
    void sendsAFieldTheCodeReadsAsAListAsAList(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/loans/loanreassignment");

        assertThat(ended).as("ended with %s; the tries: %s", ended.getText(), lending.served())
                .extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED);
    }
}
