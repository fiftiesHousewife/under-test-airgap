package io.github.fiftieshousewife.airgap.localstart.databases;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Pattern;

/**
 * H2's jars for the loop's statement check: those on the start's class path, or else fetched through the build's
 * repositories and checked, as for the start (see {@link DialectStandIns#withH2}); none if neither can be had.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's own class path")
public final class H2Jars {

    private static final Pattern H2_JAR = Pattern.compile("h2-\\d[\\w.-]*\\.jar");

    private H2Jars() {
    }

    /**
     * @param command the start's command
     * @param libraries how the build fetches H2
     * @return H2's jars, or none
     */
    public static List<File> of(final List<String> command, final ServerLibraries libraries) {
        final int classPath = classPathAt(command);
        final List<File> found = classPath < 0 ? Collections.<File>emptyList() : onClassPath(command.get(classPath));
        return found.isEmpty() ? fetchedOrNone(libraries) : found;
    }

    // Where the command's class path is, after -cp or -classpath, or -1 if it names none
    static int classPathAt(final List<String> command) {
        final int classPath = Math.max(command.indexOf("-cp"), command.indexOf("-classpath")) + 1;
        return classPath > 0 && classPath < command.size() ? classPath : -1;
    }

    // H2's jars on the class path, by their file names: h2-<version>.jar, not one merely holding "h2-"
    static List<File> onClassPath(final String classPath) {
        final List<File> found = new ArrayList<>();
        for (final String entry : classPath.split(Pattern.quote(File.pathSeparator))) {
            if (H2_JAR.matcher(new File(entry).getName()).matches()) {
                found.add(new File(entry));
            }
        }
        return found;
    }

    // H2's jars fetched through the build's repositories, each checked to be the one the loop was built with
    static List<File> fetched(final ServerLibraries libraries) throws IOException {
        final List<File> h2 = libraries.fetch(Collections.singletonList(PostgresLibraries.h2()), "none");
        PostgresLibraries.check(h2);
        return h2;
    }

    private static List<File> fetchedOrNone(final ServerLibraries libraries) {
        try {
            return fetched(libraries);
        } catch (IOException unavailable) {
            return Collections.emptyList();
        }
    }
}
