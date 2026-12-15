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

// A create whose documented accounting rule, its example, needs an account of a type no row holds: only the rule's
// other value can be made
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingFeeProductsTest {

    @Test
    void triesTheOtherValuesOfAFieldsDocumentedSetBeforeFallingBack(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/feeproducts");

        assertThat(ended).as("%s after the tries: %s", ended, lending.served()).extracting(Next::getStep)
                .isEqualTo(Next.Step.SUCCEEDED);
    }
}
