package io.github.fiftieshousewife.airgap.localstart.secondstart;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.accepting.Relaunch;
import io.github.fiftieshousewife.airgap.localstart.files.Folders;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Once the explorer is done, the application started once more, alone, given the settings the generated tests give
 * it, so each table's rows at that start can be compared with those the explorer started from: a column that differs
 * between the starts is set afresh at each, and
 * the generated tests' check of the starting data leaves it out; a table holding another number of rows isn't
 * checked. The explorer's files are moved aside while it starts, and put back; the second start's are kept in
 * {@code second-start/} in the loop's folder.
 */
public final class SecondStart {

    public static final String FOLDER = "second-start";
    private static final List<String> BUILT = Arrays.asList("start.log", "schemas", "stand-ins",
            "h2-compatibility.json");

    private SecondStart() {
    }

    /**
     * @param folder the loop's folder, holding the explorer's start log, {@code <report>-data-start.jsonl}
     * @param startOnly starts the application alone, keeping each table as it starts
     * @return the console's rows saying what the second start found; none if the explorer kept no start
     * @throws IOException if the loop's files can't be moved, read or written
     * @throws InterruptedException if the build is stopped
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own folder and files")
    public static List<String> after(final File folder, final Relaunch startOnly)
            throws IOException, InterruptedException {
        final File first = StartChecks.startLogIn(folder);
        if (first == null) {
            return Collections.emptyList();
        }
        final String stem = first.getName().substring(0, first.getName().length() - StartRows.START_LOG.length());
        final File kept = new File(folder, FOLDER);
        final Path aside = Files.createTempDirectory(folder.toPath(), "first-start");
        try {
            moved(folder, stem, aside.toFile());
            startOnly.run();
            Folders.removed(kept.toPath());
            moved(folder, stem, kept);
        } finally {
            moved(aside.toFile(), stem, folder);
            Files.delete(aside);
        }
        return StartChecks.write(first, new File(kept, first.getName()));
    }

    // The report's files, <stem>.jsonl and <stem>-*, the start's log and what the loop built from them, moved from one
    // folder into the other: a launch clears what the loop built, and the tests are written from the first run's
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own folder and files")
    private static void moved(final File from, final String stem, final File into) throws IOException {
        Files.createDirectories(into.toPath());
        final File[] files = from.listFiles((ignoredFolder, name) -> BUILT.contains(name) || name.startsWith(stem + "-")
                || name.startsWith(stem + "."));
        for (final File each : files == null ? new File[0] : files) {
            Files.move(each.toPath(), new File(into, each.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
