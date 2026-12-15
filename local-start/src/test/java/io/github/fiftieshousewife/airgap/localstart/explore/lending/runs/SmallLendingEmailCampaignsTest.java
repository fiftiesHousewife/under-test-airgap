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

// A create whose code passes a locale its operation does not list to Objects.requireNonNull, named: the
// NullPointerException's message is the name, so the field is added with the example the document gives it elsewhere
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingEmailCampaignsTest {

    @Test
    void addsTheFieldANullPointerExceptionsMessageNames(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        assertThat(CreatesOnLending.run(lending, folder).get("POST /api/email/campaign"))
                .as("the tries: %s", lending.served()).extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED);
    }
}
