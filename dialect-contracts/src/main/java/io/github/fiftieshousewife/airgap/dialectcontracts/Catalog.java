package io.github.fiftieshousewife.airgap.dialectcontracts;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

// What the standard catalog (information_schema, which Postgres and H2 both have) says of a schema: each unique
// constraint by its table and columns, its name left out since an unnamed one is named differently by each; each
// sequence with its start and step, but not one behind a generated column (Postgres's <table>_<column>_seq, H2's
// system sequences); the names of all constraints, so their indexes are left out; and each change Liquibase recorded,
// with how it ran.
@SuppressFBWarnings(value = "SQL_INJECTION_JDBC",
        justification = "Constant queries of the standard catalog, in a test")
final class Catalog {

    static final Set<String> LIQUIBASE = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "databasechangelog", "databasechangeloglock")));

    private static final String UNIQUES_QUERY = "SELECT tc.table_name, tc.constraint_name, kcu.column_name"
            + " FROM information_schema.table_constraints tc JOIN information_schema.key_column_usage kcu"
            + " ON kcu.constraint_name = tc.constraint_name AND kcu.table_name = tc.table_name"
            + " AND kcu.constraint_schema = tc.constraint_schema"
            + " WHERE tc.constraint_type = 'UNIQUE' AND tc.table_schema = ? ORDER BY kcu.ordinal_position";
    private static final String SEQUENCES = "SELECT sequence_name || ' start ' || start_value || ' by ' || increment"
            + " FROM information_schema.sequences WHERE sequence_schema = ?";

    private final Connection connection;
    private final String schema;
    private final Set<String> generatedSequences = new HashSet<>();
    private Set<String> constraints;

    Catalog(final Connection connection, final String schema) {
        this.connection = connection;
        this.schema = schema;
    }

    void generated(final String sequence) {
        generatedSequences.add(sequence);
    }

    Set<String> constraintNames() throws SQLException {
        if (constraints == null) {
            constraints = new HashSet<>(column("SELECT constraint_name FROM information_schema.table_constraints"
                    + " WHERE table_schema = ?"));
        }
        return constraints;
    }

    List<String> lines() throws SQLException {
        final List<String> lines = new ArrayList<>(uniques());
        column(SEQUENCES).stream()
                .filter(this::isOwn)
                .forEach(sequence -> lines.add("sequence " + sequence));
        Changes.recorded(connection).forEach(change -> lines.add("change " + change));
        return lines;
    }

    // A sequence the schema made itself, not one behind a generated column
    private boolean isOwn(final String sequence) {
        final String name = sequence.substring(0, sequence.indexOf(' '));
        return !generatedSequences.contains(name) && !name.startsWith("system_sequence");
    }

    private List<String> uniques() throws SQLException {
        final Map<String, List<String>> columns = new TreeMap<>();
        try (PreparedStatement statement = connection.prepareStatement(UNIQUES_QUERY)) {
            statement.setString(1, schema);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    columns.computeIfAbsent(lower(rows.getString(1)) + "\u0000" + lower(rows.getString(2)),
                            ignoredKey -> new ArrayList<>()).add(lower(rows.getString(3)));
                }
            }
        }
        final List<String> lines = new ArrayList<>();
        columns.forEach((key, each) -> lines.add("unique " + key.substring(0, key.indexOf('\u0000')) + " ("
                + String.join(", ", each) + ")"));
        return lines;
    }

    private List<String> column(final String sql) throws SQLException {
        final List<String> values = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, schema);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    values.add(lower(rows.getString(1)));
                }
            }
        }
        return values;
    }

    private static String lower(final String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
