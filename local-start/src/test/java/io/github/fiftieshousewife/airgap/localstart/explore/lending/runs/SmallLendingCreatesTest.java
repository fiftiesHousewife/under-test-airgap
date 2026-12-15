package io.github.fiftieshousewife.airgap.localstart.explore.lending.runs;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Next;
import io.github.fiftieshousewife.airgap.localstart.explore.lending.SmallLending;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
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

        assertThat(notMade(ends)).as("the creates not made, each with how it ended").isEmpty();
    }

    // The working-capital product's bucket is looked up by the value sent and finds no row: the last lookup that misses
    // is by the bucket's own marker, not an example two fields share, and a row is then made for it
    @Test
    void narrowsTheWorkingCapitalProductsBucketLookupDownToItsOwnMarker(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();
        CreatesOnLending.run(lending, folder);
        final List<String> misses = RecordedMisses.in(folder.resolve("calls-sql.jsonl"), "m_delinquency_bucket");

        assertThat(misses).as("the bucket's lookups that found nothing, after %s", lending.served().stream()
                .filter(each -> each.contains("working-capital")).collect(Collectors.toList()))
                .isNotEmpty().last().isNotEqualTo("1");
    }

    // A create run again on the same database, as a fresh row for an update or a delete is made: the loan product's
    // documented short name is taken, and a fresh one must fit its 4 characters
    @Test
    void makesEveryCreateAtTheTopLevelAgainOnTheSameDatabase(@TempDir final Path folder)
            throws IOException, SQLException, InterruptedException {
        final SmallLending lending = new SmallLending();
        CreatesOnLending.run(lending, folder);
        final Map<String, Next> again = CreatesOnLending.run(lending, folder);

        assertThat(notMade(again)).as("the creates not made the second time, each with how it ended").isEmpty();
    }

    // Each POST endpoint that didn't succeed but for the two-factor routes, served only with two-factor login on
    private static Map<String, String> notMade(final Map<String, Next> ends) {
        return ends.entrySet().stream().filter(end -> end.getValue().getStep() != Next.Step.SUCCEEDED)
                .filter(end -> !CreatesOnLending.SERVED_WITH_TWO_FACTOR.contains(end.getKey()))
                .collect(Collectors.toMap(Map.Entry::getKey, end -> String.valueOf(end.getValue().getText())));
    }
}
