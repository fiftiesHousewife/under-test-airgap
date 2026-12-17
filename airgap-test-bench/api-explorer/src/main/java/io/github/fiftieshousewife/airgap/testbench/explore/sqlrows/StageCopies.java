package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import io.github.fiftieshousewife.airgap.dialects.data.Baseline;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.dialects.sql.SqlFile;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;

// One stand-in database's copy of each stage's rows inside H2 (see Baseline), each in a schema of its own, put back
// table by table: only the tables changed since, a table created since dropped. A success from a stage keeps the
// rows it added or changed, and H2's script of each table it created, so the next stage is the stage with each
// success's added and no request is sent again. Keys go on from where they are, so two successes' rows never share one
final class StageCopies {

    private static final Pattern NOT_PLAIN = Pattern.compile("[^A-Z0-9]+");

    private final ConnectionDatabase database;
    private final Map<String, Baseline> stages = new HashMap<>();
    private final SuccessRows successes;

    StageCopies(final Connection connection) {
        this.database = new ConnectionDatabase(connection);
        this.successes = new SuccessRows(database);
    }

    void save(final String stage) throws SQLException {
        stages.put(stage, fromH2(() -> Baseline.keepIn(database, schema("AIRGAP_STAGE_", stage))));
    }

    // Whether the stage's rows were put back; false if the stage wasn't kept here, or a table it held was dropped
    boolean putBack(final String stage) throws SQLException {
        final Baseline baseline = stages.get(stage);
        if (baseline == null) {
            return false;
        }
        dropMadeSince(stage);
        return fromH2(() -> baseline.revert(database));
    }

    // Forgets every stage's copy, as a put-back of a whole script replaces them
    void forget() {
        stages.clear();
        successes.forget();
    }

    void keep(final String endpoint, final String stage) throws SQLException {
        final Baseline baseline = stages.get(stage);
        if (baseline != null) {
            successes.keep(endpoint, baseline, copiedIn(stage));
        }
    }

    List<String> add(final String endpoint) throws SQLException {
        return successes.add(endpoint);
    }

    // What H2 gives, Baseline's checked exception as what H2 throws
    static <T> T fromH2(final Callable<T> call) throws SQLException {
        try {
            return call.call();
        } catch (SQLException | RuntimeException thrown) {
            throw thrown;
        } catch (Exception thrown) {
            throw new SQLException(thrown);
        }
    }


    // Drops each table created since the stage was kept: no copy of it can put it back
    private void dropMadeSince(final String stage) throws SQLException {
        final List<String> copied = copiedIn(stage);
        for (final String[] table : database.rows(SqlFile.of("baseline-tables"), 3)) {
            if (!copied.contains(table[0] + "." + table[1])) {
                database.run(Sql.of("DROP TABLE {} CASCADE", Sql.name(table[0], table[1])));
            }
        }
    }

    // Each table the stage's copy holds, as schema.table
    private List<String> copiedIn(final String stage) throws SQLException {
        final List<String> copied = new ArrayList<>();
        database.rows(SqlFile.of("schema-tables"), 1, schema("AIRGAP_STAGE_", stage))
                .forEach(row -> copied.add(row[0]));
        return copied;
    }

    // AIRGAP_STAGE_STAGE_1 for stage-1, as H2 folds a plain name
    static String schema(final String start, final String name) {
        return start + NOT_PLAIN.matcher(name.toUpperCase(Locale.ROOT)).replaceAll("_");
    }
}
