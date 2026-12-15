package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// A create saved as a JPA application saves an entity: the note must hold no id of its own, and names its client as
// an object holding the client's id, which only the INSERT's foreign key checks
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingNotesTest {

    private static final String NOTES = "POST /api/client-notes";

    @Test
    void makesANoteLeavingOutItsOwnIdAndNamingAClientMade(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();
        final Map<String, Next> ends = CreatesOnLending.run(lending, folder);

        assertThat(ends.get(NOTES).getStep()).as("the notes' tries: %s", lending.served().stream()
                .filter(each -> each.contains("client-notes")).collect(Collectors.toList()))
                .isEqualTo(Next.Step.SUCCEEDED);
    }
}
