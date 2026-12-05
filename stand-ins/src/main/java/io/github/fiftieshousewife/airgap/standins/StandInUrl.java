package io.github.fiftieshousewife.airgap.standins;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// A jdbc:airgap: URL: jdbc:airgap:<dialect>:<database>, then any of ;schema=<file>, ;stubs=<file> and
// ;rules=<folder of the project's own rules>, each a path from the folder the component runs in.
final class StandInUrl {

    static final String PREFIX = "jdbc:airgap:";
    private static final List<String> FILES = Arrays.asList("schema", "stubs", "rules");

    private final String dialect;
    private final String database;
    private final Map<String, File> files;

    private StandInUrl(final String dialect, final String database, final Map<String, File> files) {
        this.dialect = dialect;
        this.database = database;
        this.files = files;
    }

    static StandInUrl of(final String url) throws SQLException {
        final String[] parts = url.substring(PREFIX.length()).split(";");
        final String[] dialectAndDatabase = parts[0].split(":", 2);
        if (dialectAndDatabase.length < 2 || dialectAndDatabase[1].isEmpty()) {
            throw new SQLException("airgap: " + url + " names no database: write " + PREFIX
                    + "<dialect>:<database>, such as " + PREFIX + "postgresql:orders");
        }
        return new StandInUrl(dialectAndDatabase[0], dialectAndDatabase[1], filesIn(parts, url));
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files the project's own URL names, read as SQL")
    private static Map<String, File> filesIn(final String[] parts, final String url) throws SQLException {
        final Map<String, File> named = new HashMap<>();
        for (final String part : Arrays.asList(parts).subList(1, parts.length)) {
            final String[] keyAndValue = part.split("=", 2);
            if (keyAndValue.length < 2 || !FILES.contains(keyAndValue[0])) {
                throw new SQLException("airgap: " + url + " has " + part + ", which isn't one of " + FILES
                        + ", each =<path>");
            }
            named.put(keyAndValue[0], new File(keyAndValue[1]));
        }
        return named;
    }

    String getDatabase() {
        return database;
    }

    // The dialect's rules, the project's own after its built-in ones, with the schema and the stubs
    Dialect rules() throws IOException {
        return Dialect.named(dialect, files.get("rules")).withSchema(files.get("schema"))
                .withStubs(files.get("stubs"));
    }
}
