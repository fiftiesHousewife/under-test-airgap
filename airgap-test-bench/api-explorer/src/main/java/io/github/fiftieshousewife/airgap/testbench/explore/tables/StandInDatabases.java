package io.github.fiftieshousewife.airgap.testbench.explore.tables;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The databases standing in, from the file the agent writes in a test bench run beside the SQL record,
 * {@code <report>-h2-servers.jsonl}: a line for each database, with its server's URL and the jar of H2 it runs.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
        justification = "The agent's file in the loop's folder, and the jar of H2 the agent found")
public final class StandInDatabases {

    private static final String RECORD_ENDING = "-sql.jsonl";

    private StandInDatabases() {
    }

    /**
     * @param record the SQL record, {@code <report>-sql.jsonl}
     * @return each database standing in, in the order the application first connected to them, each at the server
     *     its newest line gives, as the agent adds a line each time the application starts; none if it served none
     * @throws IOException if the servers' file can't be read
     */
    public static List<StandInDatabase> beside(final File record) throws IOException {
        final File servers = new File(record.getParentFile(), record.getName().replace(RECORD_ENDING,
                "-h2-servers.jsonl"));
        if (!servers.isFile()) {
            return Collections.emptyList();
        }
        final Map<String, StandInDatabase> databases = new LinkedHashMap<>();
        for (final String line : Files.readAllLines(servers.toPath(), StandardCharsets.UTF_8)) {
            final Map<?, ?> server = Values.object(JsonText.parse(line), servers.getName());
            final String database = Values.text(server, "database", "");
            databases.put(database, StandInDatabase.builder().database(database).url(Values.text(server, "url", ""))
                    .user(Values.text(server, "user", "sa"))
                    .jar(new File(Values.text(server, "h2_jar", ""))).build());
        }
        return new ArrayList<>(databases.values());
    }

    /**
     * @param databases the stand-in databases served beside a record
     * @return a connection to the one with the most tables
     * @throws SQLException if none is served, or one can't be read
     */
    public static Connection largest(final List<StandInDatabase> databases) throws SQLException {
        return largestOf(databases).connect();
    }

    // The one with the most tables; fails if none is served, or one can't be read
    private static StandInDatabase largestOf(final List<StandInDatabase> databases) throws SQLException {
        StandInDatabase largest = null;
        int most = -1;
        for (final StandInDatabase database : databases) {
            final int tables = tablesIn(database);
            if (tables > most) {
                largest = database;
                most = tables;
            }
        }
        if (largest == null) {
            throw new SQLException("No stand-in database is served beside the record");
        }
        return largest;
    }

    /**
     * @param connection a connection to one of the databases
     * @param databases the stand-in databases served beside a record
     * @return the name of the one it reaches, as the stand-in names its data; none if no database is served at its URL
     * @throws SQLException if the connection's URL can't be read
     */
    public static Optional<String> nameOf(final Connection connection, final List<StandInDatabase> databases)
            throws SQLException {
        final String url = connection.getMetaData().getURL();
        return databases.stream().filter(each -> each.getUrl().equals(url)).map(StandInDatabase::name).findFirst();
    }

    private static int tablesIn(final StandInDatabase database) throws SQLException {
        try (Connection connection = database.connect()) {
            return Catalog.read(connection).names().size();
        }
    }
}
