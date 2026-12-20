package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.hook;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;

// The solver, loaded from its own class path into a class loader of its own, and loaded again only once one of its
// classes changes, so what it read stays from one request to the next
final class SolverLoader {

    private static final String SOLVER_CLASS = "io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve"
            + ".InAppSolver";
    private static URLClassLoader loaded;
    private static long loadedStamp;
    private static Object loadedSolver;

    private SolverLoader() {
    }

    @SuppressWarnings("unchecked")
    @SuppressFBWarnings(value = "DP_CREATE_CLASSLOADER_INSIDE_DO_PRIVILEGED",
            justification = "The test bench runs the application with no security manager")
    static synchronized Function<Map<String, Object>, String> solver(final String classpath) throws Exception {
        final long stamp = newestChange(classpath);
        if (loaded == null || stamp != loadedStamp) {
            if (loaded != null) {
                ((AutoCloseable) loadedSolver).close();
                loaded.close();
            }
            final ClassLoader platform = (ClassLoader) ClassLoader.class.getMethod("getPlatformClassLoader")
                    .invoke(null);
            loaded = new URLClassLoader(urls(classpath), platform);
            loadedStamp = stamp;
            loadedSolver = Class.forName(SOLVER_CLASS, true, loaded).getConstructor().newInstance();
        }
        return (Function<Map<String, Object>, String>) loadedSolver;
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "Reads the solver's own class folders, which the agent's argument names")
    private static long newestChange(final String classpath) throws IOException {
        long stamp = 0;
        for (final String p : classpath.split(":")) {
            final Path dir = Paths.get(p);
            if (!Files.isDirectory(dir)) {
                continue;
            }
            try (Stream<Path> all = Files.walk(dir)) {
                stamp = Math.max(stamp, all.mapToLong(f -> f.toFile().lastModified()).max().orElse(0));
            }
        }
        return stamp;
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN",
            justification = "Reads the solver's own class folders, which the agent's argument names")
    static URL[] urls(final String classpath) throws MalformedURLException {
        final List<URL> out = new ArrayList<>();
        for (final String p : classpath.split(":")) {
            out.add(Paths.get(p).toUri().toURL());
        }
        return out.toArray(new URL[0]);
    }
}
