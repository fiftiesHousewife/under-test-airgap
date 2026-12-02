package io.github.fiftieshousewife.airgap.agent.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

// One line of jdbc-redirects.txt, as the local-start loop writes it: <host> <port> <dialect>, then, where the system's
// schema is kept or inferred, its schema file. A schema file is taken only from under the project's testing/ folder or
// the report's own folder, where the loop writes; any other is passed over, so the file can't have the stand-in run SQL
// from anywhere else.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Only checked here, never read")
final class RedirectLines {

    private RedirectLines() {
    }

    // The host and port, the dialect, and the schema file or null; or nothing if the line isn't a redirect
    static String[] read(final String line, final File root, final Path report) {
        final String[] parts = line.trim().split("\\s+", 4);
        if (line.startsWith("#") || parts.length < 3) {
            return new String[0];
        }
        return new String[] {Ascii.lowerCase(parts[0]) + ":" + parts[1], parts[2], schemaOf(parts, root, report)};
    }

    private static String schemaOf(final String[] parts, final File root, final Path report) {
        final String schema = parts.length == 4 ? parts[3].trim() : null;
        return schema != null && isAllowed(new File(schema), root, report) ? schema : null;
    }

    private static boolean isAllowed(final File schema, final File root, final Path report) {
        final Path folder = report.toAbsolutePath().getParent();
        try {
            final String file = schema.getCanonicalPath();
            return isUnder(file, new File(root, "testing")) || folder != null && isUnder(file, folder.toFile());
        } catch (IOException unreadable) {
            return false;
        }
    }

    private static boolean isUnder(final String file, final File folder) throws IOException {
        return file.startsWith(folder.getCanonicalPath() + File.separator);
    }
}
