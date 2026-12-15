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

// A create whose code reads a map the document lists with no keys, with no null check: the null's 500 shows from the
// getter's return type that the field is a map, so the next try sends one. The keys it needs are rows of a table,
// which the explorer doesn't read yet (see CreatesOnLending)
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingHooksTest {

    @Test
    void sendsAnObjectToAFieldTheCodeReadsAsAMap(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();
        CreatesOnLending.run(lending, folder);

        assertThat(lending.served()).as("the tries").anyMatch(served -> served.contains("\"config\":{}"));
    }
}
