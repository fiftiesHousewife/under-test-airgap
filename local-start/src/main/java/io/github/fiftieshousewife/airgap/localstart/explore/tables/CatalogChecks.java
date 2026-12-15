package io.github.fiftieshousewife.airgap.localstart.explore.tables;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.SqlFile;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

// The CHECK constraints that hold one column alone, read from the catalog (queries/check-constraints.sql beside the
// dialects' SqlFile): a rule on one field's values. One over several columns is a rule across fields, left out. A
// database whose catalog lacks the views has none
@SuppressFBWarnings(value = {"SQL_INJECTION_JDBC", "SQL_PREPARED_STATEMENT_GENERATED_FROM_NONCONSTANT_STRING"},
        justification = "A fixed query read from a file on the class path, with nothing bound to it")
final class CatalogChecks {

    private CatalogChecks() {
    }

    // Each clause, by its table's and column's names in small letters
    static Map<List<String>, String> of(final Connection connection) {
        final Map<String, List<String[]>> byConstraint = new LinkedHashMap<>();
        try (PreparedStatement query = connection.prepareStatement(SqlFile.text("check-constraints"));
                ResultSet rows = query.executeQuery()) {
            while (rows.next()) {
                byConstraint.computeIfAbsent(rows.getString(1), ignored -> new ArrayList<>())
                        .add(new String[] {rows.getString(2), rows.getString(3), rows.getString(4)});
            }
        } catch (SQLException unread) {
            return new HashMap<>();
        }
        return byConstraint.values().stream().filter(columns -> columns.size() == 1).map(columns -> columns.get(0))
                .collect(Collectors.toMap(row -> Arrays.asList(row[0], row[1]), row -> row[2], (one, ignored) -> one));
    }

    // The columns, each with the clause of a CHECK on it alone
    static List<Column> on(final List<Column> columns, final String table, final Map<List<String>, String> checks) {
        return columns.stream().map(column -> column.toBuilder().check(checks.get(Arrays.asList(
                table.toLowerCase(Locale.ROOT), column.getName().toLowerCase(Locale.ROOT)))).build())
                .collect(Collectors.toList());
    }
}
