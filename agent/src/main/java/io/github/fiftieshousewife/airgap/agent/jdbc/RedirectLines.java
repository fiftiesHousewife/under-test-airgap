package io.github.fiftieshousewife.airgap.agent.jdbc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.text.Ascii;
import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

// One line of jdbc-redirects.txt: <host> <port> <dialect>, then, where the system's schema is kept or inferred, its
// schema file, and last, in any order, stubs=<file> where a person keeps its procedures' stubs, and database=<name>
// to send every connection to one database whatever the application names. A file is taken only from under the
// project's testing/ folder or the report's own folder, where the loop writes; any other is passed over, so the line
// can't have the stand-in read SQL or answers from anywhere else. Stubs may be classpath:<resource> instead, a fixture
// beside a component's tests, read through the application's class loader. A database's name is letters, digits, _
// and - only, since it becomes part of H2's URL.
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Only checked here, never read")
final class RedirectLines {

    static final String CLASS_PATH = "classpath:";
    private static final String STUBS = " stubs=";
    private static final String DATABASE = " database=";
    private static final List<String> OPTIONS = Arrays.asList(STUBS, DATABASE);
    private static final int NOT_FOUND = -1;
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_-]+");

    private RedirectLines() {
    }

    // The host and port, the dialect, the schema file or null, the stubs' file or resource or null, and the database
    // or null; or nothing if the line isn't a redirect
    static String[] read(final String line, final File root, final Path report) {
        final String[] parts = SPACES.split(line.substring(0, firstOption(line)).trim(), 4);
        if (line.startsWith("#") || parts.length < 3) {
            return new String[0];
        }
        return new String[] {Ascii.lowerCase(parts[0]) + ":" + parts[1], parts[2],
            allowed(parts.length == 4 ? parts[3] : null, root, report), stubsOf(option(line, STUBS), root, report),
            named(option(line, DATABASE))};
    }

    // The database's name, if it is one H2's URL may hold; else null
    private static String named(final String database) {
        return database != null && NAME.matcher(database).matches() ? database : null;
    }

    // Where the first option starts, or the line's end
    private static int firstOption(final String line) {
        int first = line.length();
        for (final String each : OPTIONS) {
            final int at = line.indexOf(each);
            first = at == NOT_FOUND ? first : Math.min(first, at);
        }
        return first;
    }

    // The option's value, up to the next option or the line's end; null if the line has none
    private static String option(final String line, final String name) {
        final int at = line.indexOf(name);
        if (at == NOT_FOUND) {
            return null;
        }
        final int start = at + name.length();
        int end = line.length();
        for (final String each : OPTIONS) {
            final int next = line.indexOf(each, start);
            end = next == NOT_FOUND ? end : Math.min(end, next);
        }
        return line.substring(start, end).trim();
    }

    // The stubs' resource on the class path, or their file if it may be read; else null
    private static String stubsOf(final String stubs, final File root, final Path report) {
        return stubs != null && stubs.startsWith(CLASS_PATH) ? stubs : allowed(stubs, root, report);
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
