package io.github.fiftieshousewife.airgap.localstart.files;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

/** A folder removed with all it holds. */
public final class Folders {

    private Folders() {
    }

    /**
     * @param folder a folder, which may not be there
     * @throws IOException if a file in it can't be deleted
     */
    public static void removed(final Path folder) throws IOException {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> all = Files.walk(folder)) {
            for (final Path each : (Iterable<Path>) all.sorted(Comparator.reverseOrder())::iterator) {
                Files.delete(each);
            }
        }
    }
}
