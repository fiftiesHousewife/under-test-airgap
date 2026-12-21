package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.BodyPaths;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.terms.Condition;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Writes the paths from a handler to each site as the spike writes them, to compare the two.
 */
public final class WalkDumpProgram {

    private WalkDumpProgram() {
    }

    /**
     * @param arguments the class path file, the top package's path, the handler's owner, name and descriptor, and
     *     the file to write
     * @throws IOException if a file can't be read or written
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "A program run by hand: it reads and writes the files its own arguments name")
    public static void main(final String... arguments) throws IOException {
        final Walker walker = ProgramClasses.of(arguments[0], arguments[1]).walker;
        final long start = System.nanoTime();
        final List<String> dump = dump(walker.paths(arguments[2], arguments[3], arguments[4]));
        final long took = (System.nanoTime() - start) / 1_000_000;
        dump.add(0, String.format(Locale.ROOT, "classes indexed %d, methods analysed %d, paths %d, %d ms",
                walker.classesIndexed(), walker.methodsAnalysed(),
                dump.stream().filter(line -> line.startsWith("SITE")).count(), took));
        Files.write(new File(arguments[5]).toPath(), dump, StandardCharsets.UTF_8);
    }

    private static List<String> dump(final List<PathTo> paths) {
        final List<String> out = new ArrayList<>();
        for (final PathTo p : paths) {
            out.add("SITE " + p.getSite());
            p.getConditions().stream().filter(WalkDumpProgram::interesting).forEach(c -> out.add("   IF " + c));
        }
        return out;
    }

    private static boolean interesting(final Condition c) {
        return BodyPaths.mentionsBody(c.getLeft()) || BodyPaths.mentionsBody(c.getRight())
                || String.valueOf(c).contains("find") || String.valueOf(c).contains("isEmpty");
    }
}
