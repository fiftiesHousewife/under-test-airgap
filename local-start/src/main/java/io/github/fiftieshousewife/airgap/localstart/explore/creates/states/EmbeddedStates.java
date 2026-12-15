package io.github.fiftieshousewife.airgap.localstart.explore.creates.states;

import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.Lookup;
import io.github.fiftieshousewife.airgap.localstart.explore.creates.tries.TryOutcome;
import io.github.fiftieshousewife.airgap.localstart.explore.guards.ThrownAt;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.EmbeddedColumns;
import io.github.fiftieshousewife.airgap.localstart.explore.nullkeys.NullEmbedded;
import io.github.fiftieshousewife.airgap.localstart.explore.servererrors.Fault;
import io.github.fiftieshousewife.airgap.localstart.explore.sqlrows.ConditionRows;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * Fills the columns of an object an entity embeds, when a try failed on a NullPointerException whose null value was
 * that object (see NullEmbedded): a row whose embedded columns are all NULL, as a row made with SQL holds in each
 * column that may be NULL, gives a null object. Each column of the last row of the entity's table the try's SQL found
 * is set to the filler a row made with SQL holds in such a column, once a run, so the same failure again sets the row
 * before it. A column that holds a value keeps it: the null may have been another value read on the same line.
 */
public final class EmbeddedStates implements Predicate<TryOutcome> {

    private static final String NULL_POINTER = "java.lang.NullPointerException";

    private final NullEmbedded embedded;
    private final FoundRows rows;
    private final Set<String> done = new HashSet<>();

    /**
     * @param embedded what reads the embedded object from the application's class files
     * @param rows the stand-in database's rows
     */
    public EmbeddedStates(final NullEmbedded embedded, final ConditionRows rows) {
        this.embedded = embedded;
        this.rows = new FoundRows(rows);
    }

    // Whether it changed a row, so the try is worth sending again
    @Override
    public boolean test(final TryOutcome outcome) {
        final Fault fault = outcome.getFault();
        if (fault == null || !NULL_POINTER.equals(fault.getException()) || outcome.getStatus() / 100 == 2) {
            return false;
        }
        return embedded.along(fault.nearFrames().stream().map(ThrownAt::of).collect(Collectors.toList()))
                .map(columns -> filled(columns, outcome.getReads())).orElse(false);
    }

    private boolean filled(final EmbeddedColumns embedding, final List<Lookup> reads) {
        final List<Lookup> found = FoundRows.of(reads, embedding.getTable());
        final Optional<Lookup> row = embedding.getColumns().isEmpty() ? Optional.empty()
                : FoundRows.notYetSet(found, embedding.getColumns().get(0), done);
        return row.isPresent() && embedding.getColumns().stream()
                .map(column -> rows.fill(row.get(), column)).reduce(false, Boolean::logicalOr);
    }
}
