package io.github.fiftieshousewife.airgap.standins;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// A jdbc:airgap: URL: jdbc:airgap:<dialect>:<database>, then any of ;schema=<file>, ;stubs=<file> and
// ;rules=<folder of the project's own rules>, each a path from the folder the component runs in. The stubs may be
// classpath:<resource> instead, a fixture beside the tests, read wherever they run from.
final class StandInUrl {

    static final String PREFIX = "jdbc:airgap:";
    private static final String CLASS_PATH = "classpath:";
    private static final List<String> FILES = Arrays.asList("schema", "stubs", "rules");

    private final String dialect;
    private final String database;
    private final Map<String, String> named;

    private StandInUrl(final String dialect, final String database, final Map<String, String> named) {
        this.dialect = dialect;
        this.database = database;
        this.named = named;
    }

    static StandInUrl of(final String url) throws SQLException {
        final String[] parts = url.substring(PREFIX.length()).split(";");
        final String[] dialectAndDatabase = parts[0].split(":", 2);
        if (dialectAndDatabase.length < 2 || dialectAndDatabase[1].isEmpty()) {
            throw new SQLException("airgap: " + url + " names no database: write " + PREFIX
                    + "<dialect>:<database>, such as " + PREFIX + "postgresql:orders");
        }
        return new StandInUrl(dialectAndDatabase[0], dialectAndDatabase[1], namedIn(parts, url));
    }

    private static Map<String, String> namedIn(final String[] parts, final String url) throws SQLException {
        final Map<String, String> named = new HashMap<>();
        for (final String part : Arrays.asList(parts).subList(1, parts.length)) {
            final String[] keyAndValue = part.split("=", 2);
            if (keyAndValue.length < 2 || !FILES.contains(keyAndValue[0])) {
                throw new SQLException("airgap: " + url + " has " + part + ", which isn't one of " + FILES
                        + ", each =<path>");
            }
            named.put(keyAndValue[0], keyAndValue[1]);
        }
        return named;
    }

    String getDatabase() {
        return database;
    }

    // The dialect's rules, the project's own after its built-in ones, with the schema and the stubs
    Dialect rules() throws IOException {
        final Dialect rules = Dialect.named(dialect, file("rules")).withSchema(file("schema"));
        final String stubs = named.get("stubs");
        return stubs != null && stubs.startsWith(CLASS_PATH)
                ? rules.withStubs(onClassPath(stubs.substring(CLASS_PATH.length())), stubs)
                : rules.withStubs(file("stubs"));
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files the project's own URL names, read as SQL")
    private File file(final String key) {
        final String path = named.get(key);
        return path == null ? null : new File(path);
    }

    private static List<String> onClassPath(final String resource) throws IOException {
        final InputStream in = AirgapDriver.class.getClassLoader().getResourceAsStream(resource);
        if (in == null) {
            throw new IOException("airgap: the stubs " + resource + " aren't on the class path");
        }
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return lines.lines().collect(Collectors.toList());
        }
    }
}
