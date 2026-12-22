package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.graph.run.RowsFound;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.CallTo;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * The rows each call on a repository finds now: the first query a request ran from that call, matched by the code
 * that ran it, run again on the stand-in database with the values it was given. A call no query is matched to, or
 * whose query isn't a select or fails, finds none known. Each query is run once.
 */
public final class QueriedRows implements RowsFound {

    private static final int MOST = 1000;
    private final Walker walker;
    private final List<RecordedQuery> queries;
    private final Connection db;
    private final Map<RecordedQuery, OptionalInt> counted = new HashMap<>();

    /**
     * @param walker the application's classes, to read the code each query was run from
     * @param queries the queries a request ran, in order
     * @param db the stand-in database, which the caller closes
     */
    @SuppressFBWarnings(value = "EI_EXPOSE_REP2", justification = "Shares the caller's connection, which it closes")
    public QueriedRows(final Walker walker, final List<RecordedQuery> queries, final Connection db) {
        this.walker = walker;
        this.queries = new ArrayList<>(queries);
        this.db = db;
    }

    @Override
    public OptionalInt of(final CallTo call) {
        return queries.stream()
                .filter(q -> q.isQuery() && CallSites.madeAt(walker, q.getCaller(), call))
                .findFirst()
                .map(q -> counted.computeIfAbsent(q, this::count))
                .orElse(OptionalInt.empty());
    }

    @SuppressFBWarnings(value = {"SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING", "SQL_INJECTION_JDBC"},
            justification = "A select the application itself ran on the stand-in database, run again as it was")
    private OptionalInt count(final RecordedQuery q) {
        try (PreparedStatement s = db.prepareStatement(q.getSql())) {
            for (int k = 0; k < q.getValues().size(); k++) {
                s.setString(k + 1, q.getValues().get(k));
            }
            return OptionalInt.of(rowsOf(s));
        } catch (SQLException unrun) {
            return OptionalInt.empty();
        }
    }

    private static int rowsOf(final PreparedStatement s) throws SQLException {
        try (ResultSet r = s.executeQuery()) {
            int rows = 0;
            while (rows < MOST && r.next()) {
                rows++;
            }
            return rows;
        }
    }
}
