package io.github.fiftieshousewife.airgap.testbench.explore.tables;

import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.ForeignKey;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabase;
import io.github.fiftieshousewife.airgap.testbench.explore.record.BesideRecord;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The console's first rows of an explore: for each database standing in, how many tables and foreign keys its schema
 * holds, how many levels they make, and the keys a cycle was broken at.
 */
public final class SchemaRows {

    private static final String MEMORY = "jdbc:h2:mem:";

    private SchemaRows() {
    }

    /**
     * @param record the SQL record, beside which the agent lists the databases it serves
     * @return a row for each database standing in
     * @throws IOException if the list can't be read
     */
    public static List<String> of(final File record) throws IOException {
        final List<String> rows = new ArrayList<>();
        for (final StandInDatabase database : BesideRecord.standIns(record)) {
            rows.add(rowFor(database));
        }
        return rows;
    }

    private static String rowFor(final StandInDatabase database) {
        final String name = nameOf(database.getDatabase());
        try (Connection connection = database.connect()) {
            final Catalog catalog = Catalog.read(connection);
            return row(name, catalog, TableLevels.of(catalog.names(), catalog.foreignKeys()));
        } catch (SQLException unread) {
            return String.format(Locale.ROOT, "schema of %s: unread, %s", name, unread.getMessage());
        }
    }

    static String row(final String name, final Catalog catalog, final TableLevels levels) {
        final String cycles = levels.broken().isEmpty() ? "" : levels.broken().stream().map(ForeignKey::toString)
                .collect(Collectors.joining(", ", "; cycles broken at ", ""));
        return String.format(Locale.ROOT, "schema of %s: %d tables, %d foreign keys, %d levels%s", name,
                catalog.names().size(), catalog.foreignKeys().size(), levels.count(), cycles);
    }

    // The database's own name, from its H2 URL: jdbc:h2:mem:orders;MODE=PostgreSQL is orders
    static String nameOf(final String url) {
        final String path = url.startsWith(MEMORY) ? url.substring(MEMORY.length()) : url;
        final int settings = path.indexOf(';');
        return settings < 0 ? path : path.substring(0, settings);
    }
}
