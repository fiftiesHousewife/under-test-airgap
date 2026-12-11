package io.github.fiftieshousewife.airgap.localstart.explore.tables;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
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
     * @return each database standing in, in the order the application first connected to them; none if the agent
     *     served none
     * @throws IOException if the servers' file can't be read
     */
    public static List<StandInDatabase> beside(final File record) throws IOException {
        final File servers = new File(record.getParentFile(), record.getName().replace(RECORD_ENDING,
                "-h2-servers.jsonl"));
        if (!servers.isFile()) {
            return Collections.emptyList();
        }
        final List<StandInDatabase> databases = new ArrayList<>();
        for (final String line : Files.readAllLines(servers.toPath(), StandardCharsets.UTF_8)) {
            final Map<?, ?> server = Values.object(JsonText.parse(line), servers.getName());
            databases.add(StandInDatabase.builder().database(Values.text(server, "database", ""))
                    .url(Values.text(server, "url", "")).user(Values.text(server, "user", "sa"))
                    .jar(new File(Values.text(server, "h2_jar", ""))).build());
        }
        return databases;
    }
}
