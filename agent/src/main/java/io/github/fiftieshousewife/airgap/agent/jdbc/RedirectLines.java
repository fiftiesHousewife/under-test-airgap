package io.github.fiftieshousewife.airgap.agent.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

// One line of jdbc-redirects.txt, as the local-start loop writes it: <host> <port> <dialect>, then, where the system's
// schema is kept or inferred, its schema file, and last, where a person keeps its procedures' stubs, stubs=<file>. A
// file is taken only from under the project's testing/ folder or the report's own folder, where the loop writes; any
// other is passed over, so the line can't have the stand-in read SQL or answers from anywhere else.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Only checked here, never read")
final class RedirectLines {

    private static final String STUBS = " stubs=";

    private RedirectLines() {
    }

    // The host and port, the dialect, the schema file or null, and the stubs' file or null; or nothing if the line
    // isn't a redirect
    static String[] read(final String line, final File root, final Path report) {
        final int stubs = line.lastIndexOf(STUBS);
        final String[] parts = (stubs < 0 ? line : line.substring(0, stubs)).trim().split("\\s+", 4);
        if (line.startsWith("#") || parts.length < 3) {
            return new String[0];
        }
        return new String[] {Ascii.lowerCase(parts[0]) + ":" + parts[1], parts[2],
            allowed(parts.length == 4 ? parts[3] : null, root, report), stubsOf(line, root, report)};
    }

    // The stubs' file the line names after stubs=, if it may; else null
    private static String stubsOf(final String line, final File root, final Path report) {
        final int at = line.lastIndexOf(STUBS);
        return at < 0 ? null : allowed(line.substring(at + STUBS.length()), root, report);
    }

    // The file, if it is one the line may name; else null
    private static String allowed(final String file, final File root, final Path report) {
        final String named = file == null ? null : file.trim();
        return named != null && isAllowed(new File(named), root, report) ? named : null;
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
