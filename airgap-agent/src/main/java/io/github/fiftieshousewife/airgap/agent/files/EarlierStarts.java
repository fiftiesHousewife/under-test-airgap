package io.github.fiftieshousewife.airgap.agent.files;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import io.github.fiftieshousewife.airgap.agent.Settings;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

// Under the local-start loop, the files in the project that the loop's starts wrote, one path a line in
// files-written.txt beside the report. An application leaves files such as a cache's lock where it runs, and the next
// start is another JVM, which would be refused its own file as one a fresh checkout lacks. Each start adds what it
// writes and reads the list, so those files are read as usual. Only paths under the build's root count: the list is
// a file anything can write, and must not open a way to a file in the home folder.
final class EarlierStarts {

    static final String FILE = "files-written.txt";
    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final String LOCAL_START = "local-start";
    private static volatile Path list;
    private static volatile String root;

    private EarlierStarts() {
    }

    // The files earlier starts wrote, or none outside a start by the loop
    static List<String> open(final Settings settings) {
        if (!LOCAL_START.equals(settings.getRun())) {
            list = null;
            return Collections.emptyList();
        }
        root = settings.getProjectFolders().get(0) + File.separator;
        list = settings.getReport().toAbsolutePath().resolveSibling(FILE);
        try {
            return Files.isRegularFile(list) ? Files.readAllLines(list, StandardCharsets.UTF_8).stream()
                    .filter(EarlierStarts::isInTheProject).collect(Collectors.toList()) : Collections.emptyList();
        } catch (IOException unreadable) {
            return Collections.emptyList();
        }
    }

    private static boolean isInTheProject(final String path) {
        return path.startsWith(root) && !path.contains(File.separator + ".." + File.separator);
    }

    // Adds a file this start wrote; one the list can't take is refused to the next start, as it was before
    static void note(final String absolute) {
        final Path into = list;
        if (into == null || !isInTheProject(absolute)) {
            return;
        }
        OWN_WORK.starts();
        try (OutputStream out = new FileOutputStream(into.toFile(), true)) {
            out.write((absolute + "\n").getBytes(StandardCharsets.UTF_8));
        } catch (IOException unwritable) {
            list = null;
        } finally {
            OWN_WORK.ends();
        }
    }
}
