package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Libraries;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

// The classes a program run by hand walks: the application's class path, from the file that lists it, and the names
// of its classes under a package
final class ProgramClasses {

    final List<String> names;
    final Walker walker;

    private ProgramClasses(final ClassPathFiles files, final List<String> names) {
        this.names = names;
        this.walker = new Walker(files, names, new Libraries(files));
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "A program run by hand: it reads the file its own argument names")
    static ProgramClasses of(final String classPathFile, final String topPackage) throws IOException {
        final ClassPathFiles files = new ClassPathFiles(Arrays.stream(new String(
                        Files.readAllBytes(new File(classPathFile).toPath()), StandardCharsets.UTF_8).trim()
                        .split("[:\\s]+"))
                .map(File::new)
                .collect(Collectors.toList()));
        return new ProgramClasses(files, files.classesUnder(topPackage)
                .stream()
                .map(path -> path.substring(0, path.length() - ".class".length()))
                .collect(Collectors.toList()));
    }
}
