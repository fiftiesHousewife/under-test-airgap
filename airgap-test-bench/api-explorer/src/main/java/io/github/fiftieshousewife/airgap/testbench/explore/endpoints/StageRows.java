package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import io.github.fiftieshousewife.airgap.testbench.explore.sqlrows.SavedCopies;
import io.github.fiftieshousewife.airgap.testbench.openapi.Operation;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import lombok.Builder;

/**
 * Makes the next stage's starting rows: a stage's copy put back, and the rows each POST endpoint that succeeded from it
 * kept when it succeeded added, in the order of their routes, then saved as the next stage's copy (see SavedCopies). No
 * request is sent again, so a success's rows are the ones it wrote.
 */
@Builder
public final class StageRows {

    private final SavedCopies copies;

    /**
     * @param stage the stage whose starting rows are put back
     * @param succeeded the POST endpoints that succeeded from them
     * @return each endpoint's rows that clashed with the rows already there, by its method and path, with H2's message
     * @throws SQLException if a stand-in database can't be put back, written or saved
     */
    public List<String> next(final int stage, final Collection<Operation> succeeded) throws SQLException {
        copies.putBack(EndpointRun.stageName(stage));
        final List<String> failed = new ArrayList<>();
        for (final Operation each : succeeded.stream().sorted(Comparator.comparing(Operation::key))
                .collect(Collectors.toList())) {
            copies.add(EndpointFolders.name(each.key()))
                    .forEach(clash -> failed.add(String.format(Locale.ROOT, "%s: %s", each.key(), clash)));
        }
        copies.save(EndpointRun.stageName(stage + 1));
        return failed;
    }
}
