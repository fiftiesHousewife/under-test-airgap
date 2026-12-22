package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.RowsFound;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.stream.Collectors;

/**
 * The rows each call on a repository found in a request, from the queries the request ran, each matched to the call
 * by the code that ran it: the most rows any found, 0 where each read to its end found none, and none where no query
 * is matched or none read to its end.
 */
public final class RecordedRows implements RowsFound {

    private final Walker walker;
    private final List<FoundRows> found;

    /**
     * @param walker the application's classes, to read the code each query was run from
     * @param found the queries a request ran
     */
    public RecordedRows(final Walker walker, final List<FoundRows> found) {
        this.walker = walker;
        this.found = new ArrayList<>(found);
    }

    @Override
    public OptionalInt of(final CallTo call) {
        final List<FoundRows> matched = found.stream()
                .filter(f -> CallSites.madeAt(walker, f.getCaller(), call))
                .collect(Collectors.toList());
        final int most = matched.stream()
                .mapToInt(FoundRows::getRows)
                .max()
                .orElse(0);
        return most > 0 || matched.stream().anyMatch(FoundRows::isWhole) ? OptionalInt.of(most) : OptionalInt.empty();
    }
}
