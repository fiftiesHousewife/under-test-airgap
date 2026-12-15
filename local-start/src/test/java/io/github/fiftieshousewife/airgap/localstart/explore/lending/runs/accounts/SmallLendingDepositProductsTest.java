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

// A create whose chart's first range must start at 0, which the document's example starts at 1000: the error names
// no field, and its arguments hold 0 and 1000, which only the range's start was sent, so the start is sent 0
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingDepositProductsTest {

    @Test
    void sendsTheValueAnErrorNamingNoFieldExpected(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        assertThat(CreatesOnLending.run(lending, folder).get("POST /api/fixeddepositproducts"))
                .as("the tries: %s", lending.served()).extracting(Next::getStep).isEqualTo(Next.Step.SUCCEEDED);
    }
}
