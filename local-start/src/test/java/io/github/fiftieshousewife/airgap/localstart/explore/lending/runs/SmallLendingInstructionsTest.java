package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create whose document gives its fields a minimum, a maximum, an exclusive minimum and a maximum length, and no
// example: the first try's values fit each, so the create is made at once
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingInstructionsTest {

    @Test
    void sendsAFirstTryThatFitsTheDocumentsLimits(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        CreatesOnLending.run(lending, folder);

        assertThat(lending.served()).as("the tries").filteredOn(served -> served.contains("/api/standinginstructions"))
                .singleElement().asString().startsWith("200");
    }
}
