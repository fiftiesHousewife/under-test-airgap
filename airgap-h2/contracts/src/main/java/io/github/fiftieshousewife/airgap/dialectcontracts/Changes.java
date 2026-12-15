package io.github.fiftieshousewife.airgap.dialectcontracts;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Each change Liquibase recorded in a database, in the order run, as <file>::<id>::<author> <how it ran>; none where
// Liquibase never ran.
final class Changes {

    private Changes() {
    }

    static List<String> recorded(final Connection connection) throws SQLException {
        if (!hasTable(connection.getMetaData(), connection.getSchema())) {
            return Collections.emptyList();
        }
        final List<String> changes = new ArrayList<>();
        try (Statement statement = connection.createStatement();
                ResultSet rows = statement.executeQuery("SELECT filename, id, author, exectype FROM databasechangelog"
                        + " ORDER BY orderexecuted")) {
            while (rows.next()) {
                changes.add(rows.getString(1) + "::" + rows.getString(2) + "::" + rows.getString(3) + " "
                        + rows.getString(4));
            }
        }
        return Collections.unmodifiableList(changes);
    }

    private static boolean hasTable(final DatabaseMetaData metadata, final String schema) throws SQLException {
        try (ResultSet tables = metadata.getTables(null, schema, "databasechangelog", new String[] {"TABLE"})) {
            return tables.next();
        }
    }
}
