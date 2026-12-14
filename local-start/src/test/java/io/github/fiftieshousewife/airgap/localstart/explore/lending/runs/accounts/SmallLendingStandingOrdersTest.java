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

// A create whose body's class declares a currency of three letters at most and months from 1 to 36, which the document
// leaves out, its examples outside both, and whose 400 names no field: the declared limits fit the first try
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingStandingOrdersTest {

    @Test
    void sendsValuesWithinTheLimitsTheBodysClassDeclaresOnTheFirstTry(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/standingorders");

        assertAll(() -> assertThat(ended).as("the tries: %s", lending.served()).extracting(Next::getStep)
                .isEqualTo(Next.Step.MADE), () -> assertThat(lending.served())
                .filteredOn(served -> served.contains(" /api/standingorders ")).hasSize(1));
    }
}
