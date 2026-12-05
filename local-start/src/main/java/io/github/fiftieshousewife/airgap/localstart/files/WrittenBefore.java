package io.github.fiftieshousewife.airgap.localstart.files;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.console.Progress;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Collectors;

/**
 * The files in the project that the loop's earlier starts wrote, which the agent lists in {@code FILE} beside the
 * report and lets the next start read as usual: an application's own leftovers, such as a cache's lock. Before the
 * starts of a run, the loop says how many there are and where the list is, so a person can see what isn't from a
 * fresh checkout. Deleting the list makes the next start refuse them again.
 */
public final class WrittenBefore {

    public static final String FILE = "files-written.txt";

    private WrittenBefore() {
    }

    /**
     * @param report the start's report, which the list is beside
     * @param progress where the loop says what it does
     * @throws IOException if the list is there and can't be read
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own file, beside its report")
    public static void tell(final File report, final Progress progress) throws IOException {
        final File list = new File(report.getAbsoluteFile().getParentFile(), FILE);
        if (!list.isFile()) {
            return;
        }
        final List<String> there = Files.readAllLines(list.toPath(), StandardCharsets.UTF_8).stream().distinct()
                .filter(path -> new File(path).exists()).collect(Collectors.toList());
        if (!there.isEmpty()) {
            progress.row("[=] reading as usual " + there.size() + " files earlier starts wrote in the project, listed"
                    + " in " + list);
        }
    }
}
