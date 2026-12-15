package io.github.fiftieshousewife.airgap.localstart.accepting;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/** What local start builds in its folder, remade by each attempt, so what a run accepts was built by that run. */
public final class BuiltFiles {

    private BuiltFiles() {
    }

    /**
     * Removes what the earlier attempt built, and its SQL record.
     *
     * @param folder local start's folder
     * @param record the SQL record, {@code <report>-sql.jsonl}
     * @throws IOException if a file can't be removed
     */
    public static void clearIn(final File folder, final File record) throws IOException {
        Files.deleteIfExists(record.toPath());
        for (final String built : new String[] {"schemas", "stand-ins"}) {
            final Path made = new File(folder, built).toPath();
            if (Files.isDirectory(made)) {
                try (Stream<Path> files = Files.walk(made)) {
                    for (final Path file : (Iterable<Path>) files.sorted(Comparator.reverseOrder())::iterator) {
                        Files.delete(file);
                    }
                }
            }
        }
    }
}
