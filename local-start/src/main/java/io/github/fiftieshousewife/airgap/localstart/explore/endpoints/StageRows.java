package io.github.fiftieshousewife.airgap.localstart.explore.endpoints;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.localstart.openapi.Operation;
import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Makes the next stage's starting rows: a stage's copy put back, each POST endpoint that succeeded from it run again
 * through the explorer, in the order of their routes, with the salt of its own test and no put-back between them, so
 * each finds the rows the ones before it wrote, and the result saved as the next stage's copy. Running the explorer
 * again, not sending the requests again, leaves the explorer to find the rows each needs, with no key to map.
 */
@Builder
public final class StageRows {

    private final SavedCopies copies;
    private final EndpointRun.Runner runner;
    private final CreatesRun.Sender sender;

    /**
     * @param stage the stage whose starting rows are put back
     * @param succeeded the POST endpoints that succeeded from them
     * @param writers the create that wrote each table's rows in the stage's starting rows, by table
     * @return those that didn't succeed again, by their method and path
     * @throws IOException if the application or the copies can't be reached
     * @throws SQLException if a stand-in database can't be put back, read or saved
     */
    public List<String> next(final int stage, final Collection<Operation> succeeded, final Map<String, String> writers)
            throws IOException, SQLException {
        copies.putBack(EndpointRun.stageName(stage));
        final List<String> failed = new ArrayList<>();
        for (final Operation each : succeeded.stream().sorted(Comparator.comparing(Operation::key))
                .collect(Collectors.toList())) {
            if (!runner.run(each, sender, new RunStart(EndpointFolders.name(each.key()), writers)).isMade()) {
                failed.add(each.key());
            }
        }
        copies.save(EndpointRun.stageName(stage + 1));
        return failed;
    }
}
