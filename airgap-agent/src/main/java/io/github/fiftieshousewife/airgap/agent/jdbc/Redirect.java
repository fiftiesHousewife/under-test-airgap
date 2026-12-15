package io.github.fiftieshousewife.airgap.agent.jdbc;

import io.github.fiftieshousewife.airgap.dialects.Dialect;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

// Where connections to one host and port go: H2 in the dialect, and one database if the line names it, else the one
// each connection asks for. Stubs named on the class path are read once, through the class loader of the first driver
// that connects, since the application's classes aren't loaded when the agent reads its lines.
final class Redirect {

    private final Dialect dialect;
    private final String database;
    private String stubsToRead;

    // dialect: the rules, with the schema and any stubs file already given; stubs: the line's stubs, read here only
    // if they are on the class path; database: the line's database, or null
    Redirect(final Dialect dialect, final String stubs, final String database) {
        this.dialect = dialect;
        this.database = database;
        this.stubsToRead = stubs != null && stubs.startsWith(RedirectLines.CLASS_PATH) ? stubs : null;
    }

    // The rules, with the stubs on the class path read through the loader the first time
    synchronized Dialect rules(final ClassLoader loader) throws IOException {
        if (stubsToRead != null) {
            final String resource = stubsToRead.substring(RedirectLines.CLASS_PATH.length());
            dialect.withStubs(linesOf(loader, resource), stubsToRead);
            stubsToRead = null;
        }
        return dialect;
    }

    // The database a connection goes to, from the one it asks for
    String databaseFor(final String asked) {
        return database == null ? asked : database;
    }

    private static List<String> linesOf(final ClassLoader loader, final String resource) throws IOException {
        final InputStream in = loader == null ? null : loader.getResourceAsStream(resource);
        if (in == null) {
            throw new IOException("airgap: the stubs " + resource + " aren't on the application's class path");
        }
        try (BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            return lines.lines().collect(Collectors.toList());
        }
    }
}
