package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.MethodRef;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Makers;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Writes each JAX-RS POST handler under a package with the entities its code saves, one line each, to check the
 * makers on an application.
 */
public final class MakersProgram {

    private static final List<String> POST_ANNOTATIONS = Arrays.asList("Ljakarta/ws/rs/POST;", "Ljavax/ws/rs/POST;");

    private MakersProgram() {
    }

    /**
     * @param arguments the class path file, the top package's path and the file to write
     * @throws IOException if a file can't be read or written
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "A program run by hand: it reads and writes the files its own arguments name")
    public static void main(final String... arguments) throws IOException {
        final ProgramClasses classes = ProgramClasses.of(arguments[0], arguments[1]);
        final Makers makers = new Makers(new DbRows(() -> classes.walker));
        final List<String> lines = classes.names.stream()
                .map(classes.walker::node)
                .filter(Objects::nonNull)
                .flatMap(MakersProgram::posts)
                .map(h -> String.format(Locale.ROOT, "%s.%s  %s", h.getOwner(), h.getName(), makers.saves(h)))
                .sorted()
                .collect(Collectors.toList());
        Files.write(new File(arguments[2]).toPath(), lines, StandardCharsets.UTF_8);
    }

    private static Stream<MethodRef> posts(final ClassNode c) {
        return c.methods.stream()
                .filter(MakersProgram::isPost)
                .map(m -> new MethodRef(c.name, m.name, m.desc));
    }

    private static boolean isPost(final MethodNode m) {
        return m.visibleAnnotations != null
                && m.visibleAnnotations.stream().anyMatch(a -> POST_ANNOTATIONS.contains(a.desc));
    }
}
