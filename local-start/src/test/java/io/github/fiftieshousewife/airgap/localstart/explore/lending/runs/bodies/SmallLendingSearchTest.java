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

// A create whose body holds a date pattern, and a date its JAX-RS resource reads into a class that takes only an ISO
// date: the date is sent as ISO writes it, though the document names a class written only to describe the body
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingSearchTest {

    @Test
    void sendsTheDateTheBodysClassReadsOnlyAsIsoWritesIt(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();

        final Next ended = CreatesOnLending.run(lending, folder).get("POST /api/search/advance");

        assertThat(ended).as("ended with %s; the tries: %s", ended.getText(), lending.served())
                .extracting(Next::getStep).isEqualTo(Next.Step.MADE);
    }
}
