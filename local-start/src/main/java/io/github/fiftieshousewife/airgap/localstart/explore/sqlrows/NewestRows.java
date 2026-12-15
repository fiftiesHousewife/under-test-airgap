package io.github.fiftieshousewife.airgap.localstart.explore.sqlrows;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.sql.Sql;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Catalog;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Column;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.StandInDatabases;
import io.github.fiftieshousewife.airgap.localstart.explore.tables.Table;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A value of the newest row in a table of the stand-in database with the most tables, the row with the highest value
 * of the table's identity column, which the database gives each row it makes in turn: the value a path field names, as
 * {@code offenderNo} names {@code offender_no}, else, for a field that ends in id, such as {@code loanId}, the identity
 * itself.
 */
@SuppressFBWarnings(value = "IMPROPER_UNICODE", justification = "Tables' and columns' names matched ignoring case, as"
        + " SQL does")
public final class NewestRows {

    private NewestRows() {
    }

    /**
     * @param record the SQL record, beside which the agent lists the stand-in databases it serves
     * @param table the table, by its name in any case
     * @param field the path field the value is for
     * @return the newest row's value for the field; none if the table has no row, no identity column, no column the
     *     field names and the field doesn't end in id, or isn't there
     * @throws IOException if the list of databases or the database can't be read
     */
    public static Optional<String> in(final File record, final String table, final String field) throws IOException {
        try (Connection connection = StandInDatabases.largest(StandInDatabases.beside(record))) {
            return in(connection, table, field);
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    /**
     * As {@link #in(File, String, String)}, for a caller that can't throw a checked exception.
     *
     * @param record the SQL record, beside which the agent lists the stand-in databases it serves
     * @param table the table, by its name in any case
     * @param field the path field the value is for
     * @return the newest row's value for the field
     */
    public static Optional<String> newestIn(final File record, final String table, final String field) {
        try {
            return in(record, table, field);
        } catch (IOException unread) {
            throw new UncheckedIOException(unread);
        }
    }

    static Optional<String> in(final Connection connection, final String table, final String field)
            throws SQLException {
        final Optional<Table> found = Catalog.read(connection).tables().stream()
                .filter(each -> each.getName().equalsIgnoreCase(table)).findFirst();
        final Optional<Column> identity = found.flatMap(NewestRows::identityOf);
        final Optional<String> named = found.flatMap(each -> columnFor(each, field));
        return identity.isPresent() && named.isPresent() ? new RowQueries(connection).value(Sql.of(
                "SELECT {} FROM {} WHERE {} = (SELECT MAX({}) FROM {})", Sql.name(named.get()),
                Sql.name(found.get().getName()), Sql.name(identity.get().getName()),
                Sql.name(identity.get().getName()), Sql.name(found.get().getName()))) : Optional.empty();
    }

    /**
     * @param record the SQL record, beside which the agent lists the stand-in databases it serves
     * @param columns the columns a read looked its value up by, each as table.column
     * @param value the value it sent
     * @return whether the newest row of a column's table now holds the value there, written in the first column for
     *     which that row held none, as a create that left the column out made it, so a read that looks a row up by it
     *     finds one
     * @throws IOException if the list of databases or the database can't be read
     */
    public static boolean putInNewestRow(final File record, final List<String> columns, final String value)
            throws IOException {
        try (Connection connection = StandInDatabases.largest(StandInDatabases.beside(record))) {
            for (final String column : columns) {
                if (putInNewestRow(connection, column, value)) {
                    new WrittenOut(connection, record).table(column.split("\\.", 2)[0]);
                    return true;
                }
            }
            return false;
        } catch (SQLException unread) {
            throw new IOException(unread);
        }
    }

    // Whether the newest row of the column's table, table.column, held none there and now holds the value; not if the
    // column can't hold it
    static boolean putInNewestRow(final Connection connection, final String column, final String value)
            throws SQLException {
        final String[] parts = column.split("\\.", 2);
        final Optional<Table> found = Catalog.read(connection).tables().stream()
                .filter(each -> parts.length == 2 && each.getName().equalsIgnoreCase(parts[0])).findFirst();
        final Optional<Column> identity = found.flatMap(NewestRows::identityOf);
        final Optional<String> named = found.flatMap(each -> columnFor(each, parts[parts.length - 1]));
        return identity.isPresent() && named.isPresent() && !named.get().equals(identity.get().getName())
                && updated(new RowQueries(connection), Sql.of(
                "UPDATE {} SET {} = {} WHERE {} = (SELECT MAX({}) FROM {}) AND {} IS NULL",
                Sql.name(found.get().getName()), Sql.name(named.get()), Sql.text(value),
                Sql.name(identity.get().getName()), Sql.name(identity.get().getName()),
                Sql.name(found.get().getName()), Sql.name(named.get())));
    }

    private static Optional<Column> identityOf(final Table table) {
        return table.getColumns().stream().filter(Column::isIdentity).findFirst();
    }

    // Whether the statement changed a row; not if the column can't hold the value, a data error (SQL state class 22)
    private static boolean updated(final RowQueries queries, final Sql update) throws SQLException {
        try {
            return queries.update(update) > 0;
        } catch (SQLException unheld) {
            if (unheld.getSQLState() == null || !unheld.getSQLState().startsWith("22")) {
                throw unheld;
            }
            return false;
        }
    }

    // The column the field names, its words joined in any case, else the identity for a field ending in id
    static Optional<String> columnFor(final Table table, final String field) {
        final String plain = plain(field);
        final Optional<String> named = table.getColumns().stream().map(Column::getName)
                .filter(name -> plain(name).equals(plain)).findFirst();
        return named.isPresent() || !plain.endsWith("id") ? named : table.getColumns().stream()
                .filter(Column::isIdentity).map(Column::getName).findFirst();
    }

    private static String plain(final String name) {
        return name.replace("_", "").toLowerCase(Locale.ROOT);
    }
}
