package io.github.fiftieshousewife.airgap.testbench.explore.paths.census;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.guards.ClassPathFiles;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.bodies.ChosenBodies;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.evaluate.Verdicts;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.values.MethodRuns;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import org.objectweb.asm.tree.analysis.AnalyzerException;

/**
 * Writes a handler's census (see {@link PathsCensus}) as JSON, from an application's compiled classes alone, with no
 * application running: rows and calls only the application decides stay undecided. Run as {@code PathsCensusProgram
 * <class path file> <handler a.b.C.name> <body file> <census file>}, the class path file holding the application's
 * class folders and jars, separated by colons or white space.
 */
public final class PathsCensusProgram {

    private PathsCensusProgram() {
    }

    /**
     * @param arguments the class path file, the handler, the body's JSON file and the file to write
     * @throws IOException if a file can't be read or written
     * @throws AnalyzerException if a method the handler calls can't be read
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The files the person running it names")
    public static void main(final String... arguments) throws IOException, AnalyzerException {
        final List<File> classPath = Arrays.stream(text(arguments[0]).trim().split("[:\\s]+"))
                .map(File::new)
                .collect(Collectors.toList());
        final ChosenBodies bodies = new ChosenBodies(new ClassPathFiles(classPath), MethodRuns.NONE);
        final List<PathTo> paths = bodies.pathsOf(arguments[1])
                .orElseThrow(() -> new IllegalArgumentException(
                        String.format(Locale.ROOT, "no such handler: %s", arguments[1])));
        final Object body = JsonText.parse(text(arguments[2]));
        final Map<String, Object> census = new LinkedHashMap<>(PathsCensus.of(paths, new Verdicts(body)));
        census.put("limits", new ArrayList<>(bodies.limitsReached()));
        Files.write(new File(arguments[3]).toPath(), JsonWriting.of(census).getBytes(StandardCharsets.UTF_8));
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "A program run by hand: it reads the files its own arguments name")
    private static String text(final String file) throws IOException {
        return new String(Files.readAllBytes(new File(file).toPath()), StandardCharsets.UTF_8);
    }
}
