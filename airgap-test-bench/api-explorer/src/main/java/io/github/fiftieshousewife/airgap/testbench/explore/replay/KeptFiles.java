package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

// Files of the loop's folder a run writes over, kept as they were: after the run, what it wrote goes to a folder of
// its own and each file is put back, or removed if it wasn't there
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Files of the loop's folder the person names")
final class KeptFiles {

    private final File folder;
    private final Map<String, Optional<byte[]>> kept = new LinkedHashMap<>();

    private KeptFiles(final File folder) {
        this.folder = folder;
    }

    static KeptFiles of(final File folder, final List<String> names) throws IOException {
        final KeptFiles files = new KeptFiles(folder);
        for (final String name : names) {
            final Path file = new File(folder, name).toPath();
            files.kept.put(name, Files.exists(file) ? Optional.of(Files.readAllBytes(file)) : Optional.empty());
        }
        return files;
    }

    void putBack(final File written) throws IOException {
        for (final Map.Entry<String, Optional<byte[]>> each : kept.entrySet()) {
            final Path file = new File(folder, each.getKey()).toPath();
            if (Files.exists(file)) {
                Files.move(file, new File(written, each.getKey()).toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            if (each.getValue().isPresent()) {
                Files.write(file, each.getValue().get());
            }
        }
    }
}
