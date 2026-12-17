package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Files of the loop's folder a run writes over, kept as they were: copied first to a folder on disk, so a run stopped
// part way loses none, and after the run what it wrote goes to a folder of its own and each file is put back, or
// removed if it wasn't there. A run won't start while an earlier one's copies wait to be put back
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files of the loop's folder the person names")
final class KeptFiles {

    static final String COPIES = "drive";
    private final File folder;
    private final File copies;
    private final List<String> names;

    private KeptFiles(final File folder, final File copies, final List<String> names) {
        this.folder = folder;
        this.copies = copies;
        this.names = names;
    }

    static KeptFiles of(final File folder, final List<String> names, final File written) throws IOException {
        final File copies = new File(written, COPIES);
        if (copies.exists()) {
            throw new IOException(String.format(Locale.ROOT, "%s holds the files of an earlier run that weren't put"
                    + " back: move them back to %s, then remove it", copies, folder));
        }
        Files.createDirectories(copies.toPath());
        for (final String name : names) {
            final Path file = new File(folder, name).toPath();
            if (Files.exists(file)) {
                Files.copy(file, new File(copies, name).toPath());
            }
        }
        return new KeptFiles(folder, copies, names);
    }

    // Each file put back even where another fails; the first failure is thrown once all are tried, and the copies
    // are kept then
    void putBack(final File written) throws IOException {
        final List<IOException> failed = new ArrayList<>();
        for (final String name : names) {
            try {
                putBack(name, written);
            } catch (IOException failure) {
                failed.add(failure);
            }
        }
        if (!failed.isEmpty()) {
            throw failed.get(0);
        }
        removeCopies();
    }

    private void removeCopies() throws IOException {
        for (final String name : names) {
            Files.deleteIfExists(new File(copies, name).toPath());
        }
        Files.delete(copies.toPath());
    }

    private void putBack(final String name, final File written) throws IOException {
        final Path file = new File(folder, name).toPath();
        final Path copy = new File(copies, name).toPath();
        if (Files.exists(file)) {
            Files.move(file, new File(written, name).toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        if (Files.exists(copy)) {
            Files.copy(copy, file);
        }
    }
}
