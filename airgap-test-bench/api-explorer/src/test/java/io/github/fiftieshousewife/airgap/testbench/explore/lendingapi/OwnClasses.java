package io.github.fiftieshousewife.airgap.testbench.explore.lendingapi;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// A package's classes copied out of the folder they were compiled into, its folders kept, so an application's own code
// is that package alone and not every test's classes beside it
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folders the classes were compiled into")
final class OwnClasses {

    private static final String CLASS = ".class";

    private OwnClasses() {
    }

    static Path copied(final Path compiled, final Package own, final Path into) throws IOException {
        final Path folder = compiled.resolve(own.getName().replace('.', '/'));
        final List<Path> classes;
        try (Stream<Path> each = Files.list(folder)) {
            classes = each.filter(file -> String.valueOf(file.getFileName()).endsWith(CLASS))
                    .collect(Collectors.toList());
        }
        final Path copies = into.resolve(compiled.relativize(folder));
        Files.createDirectories(copies);
        for (final Path file : classes) {
            Files.copy(file, copies.resolve(String.valueOf(file.getFileName())));
        }
        return into;
    }

    // The folder or jar a class was compiled into
    static File folderOf(final Class<?> type) throws IOException {
        try {
            return new File(type.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException unread) {
            throw new IOException(unread);
        }
    }
}
