package io.github.fiftieshousewife.airgap.localstart.explore.lending;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.Next;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

// The creates in the order of the tables on the small lending API, as they run on a real application: each create at
// the top level of its document is made
@Tag("no-sandbox")
@Timeout(120)
class SmallLendingCreatesTest {

    @Test
    void makesEveryCreateAtTheTopLevel(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final Map<String, Next> ends = CreatesOnLending.run(new SmallLending(), folder);

        assertThat(ends.entrySet().stream().filter(end -> end.getValue().getStep() != Next.Step.MADE)
                .collect(Collectors.toMap(Map.Entry::getKey, end -> String.valueOf(end.getValue().getText()))))
                .as("the creates not made, each with how it ended").isEmpty();
    }
}
