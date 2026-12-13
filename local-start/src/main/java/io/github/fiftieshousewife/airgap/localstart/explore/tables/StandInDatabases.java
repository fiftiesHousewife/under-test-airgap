package io.github.fiftieshousewife.airgap.localstart.explore.tables;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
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

/**
 * The databases standing in, from the file the agent writes in a local start beside the SQL record,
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
     * @return a connection to the one with the most tables, the others closed
     * @throws SQLException if none is served, or one can't be read
     */
    public static Connection largest(final List<StandInDatabase> databases) throws SQLException {
        Connection largest = null;
        int most = -1;
        for (final StandInDatabase database : databases) {
            final Connection connection = database.connect();
            final int tables = Catalog.read(connection).names().size();
            if (tables > most) {
                closeQuietly(largest);
                largest = connection;
                most = tables;
            } else {
                connection.close();
            }
        }
        if (largest == null) {
            throw new SQLException("No stand-in database is served beside the record");
        }
        return largest;
    }

    private static void closeQuietly(final Connection connection) throws SQLException {
        if (connection != null) {
            connection.close();
        }
    }
}
