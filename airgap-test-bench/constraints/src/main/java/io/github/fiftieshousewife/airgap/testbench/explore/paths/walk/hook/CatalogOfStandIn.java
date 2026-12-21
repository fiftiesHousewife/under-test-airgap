package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.Catalog;
import io.github.fiftieshousewife.airgap.testbench.explore.catalog.StandInDatabases;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Locale;
import java.util.Set;

// The catalog of the stand-in database with the most tables, as the explorer reads its rows from, of the tables named:
// a large application's whole catalog takes a query or more for each of its many tables
final class CatalogOfStandIn {

    private CatalogOfStandIn() {
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "A program run by hand: it reads the agent's file its own argument names")
    static Catalog read(final String servers, final Set<String> tables) throws IOException, SQLException {
        try (Connection connection = StandInDatabases.largest(StandInDatabases.listedIn(new File(servers)))) {
            return Catalog.read(connection, table -> tables.contains(table.toLowerCase(Locale.ROOT)));
        }
    }
}
