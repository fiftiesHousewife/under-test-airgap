package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

/**
 * The key of the newest row in a table of the stand-in database with the most tables: the highest value of its
 * identity column, which the database gives each row it makes in turn.
 */
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Tables' names matched ignoring case, as SQL does")
public final class NewestRows {

    private NewestRows() {
    }

    /**
     * @param record the SQL record, beside which the agent lists the stand-in databases it serves
     * @param table the table, by its name in any case
     * @return the newest row's key; none if the table has no row, no identity column, or isn't there
     * @throws IOException if the list of databases can't be read
     * @throws SQLException if the database can't be read
     */
    public static Optional<String> in(final File record, final String table) throws IOException, SQLException {
        try (Connection connection = StandInDatabases.largest(StandInDatabases.beside(record))) {
            final Optional<Table> found = Catalog.read(connection).tables().stream()
                    .filter(each -> each.getName().equalsIgnoreCase(table)).findFirst();
            final Optional<Column> identity = found.flatMap(each -> each.getColumns().stream()
                    .filter(Column::isIdentity).findFirst());
            return identity.isPresent() ? new RowQueries(connection).value(Sql.of("SELECT MAX({}) FROM {}",
                    Sql.name(identity.get().getName()), Sql.name(found.get().getName()))) : Optional.empty();
        }
    }
}
