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

// A create whose code reads a value its document doesn't list, passed to a method whose lambda unboxes it: the 500
// the null value causes names it, read from the frames the exception passed, and the next try sends it
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingTemplatesTest {

    @Test
    void sendsTheValueTheFramesOfANullValuesExceptionName(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        CreatesOnLending.run(lending, folder);

        assertThat(lending.served()).filteredOn(served -> served.contains(" /api/templates "))
                .anyMatch(served -> served.startsWith("500 ")).anyMatch(served -> served.contains("\"type\":"));
    }
}
