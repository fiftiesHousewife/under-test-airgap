package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.SolveOptions;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.SolveRecording;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Libraries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.PathsFile;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.PathsStamp;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.found.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflections;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.objectweb.asm.tree.MethodNode;

/**
 * The solver inside the application: given a request for a handler, the body the handler's rules allow. The hook loads
 * it in a class loader of its own and keeps it from one request to the next, with the classes it has read, the paths
 * files it has read, the stand-in database's connection and what reflection found; each request is solved afresh.
 */
public final class InAppSolver implements Function<Map<String, Object>, String>, AutoCloseable {

    final DbRows rows = new DbRows(() -> this.walker);
    final Reflections reflections = new Reflections();
    Walker walker;
    private final Map<String, Object[]> pathsRead = new HashMap<>();
    private String stamp = "";

    /** A solver that reads the classes in the folders the first request names. */
    public InAppSolver() {
        this(null);
    }

    InAppSolver(final Walker walker) {
        this.walker = walker;
    }

    /**
     * @param request the folders of the application's classes as {@code dirsText}, its class loader as {@code app},
     *     the handler's object as {@code self}, the request's arguments by slot as {@code realArgs}, where the report
     *     goes as {@code out}, the stand-in database's URL as {@code db}, and the run's arguments as {@code run}
     * @return the body chosen, as JSON
     */
    @Override
    public synchronized String apply(final Map<String, Object> request) {
        try {
            load((String) request.get("dirsText"), (ClassLoader) request.get("app"));
            rows.open((String) request.get("db"));
            final HandlerCall call = callOf(request);
            final PrintStream out = (PrintStream) request.get("out");
            try (SolveRecording recorded = SolveRecording.started(recordingFile(call.getRealArgs()))) {
                recorded.describe().ifPresent(out::println);
                return new Solve(this, call, out).run();
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static HandlerCall callOf(final Map<String, Object> request) {
        final String[] run = (String[]) request.get("run");
        return HandlerCall.builder()
                .app((ClassLoader) request.get("app"))
                .self(request.get("self"))
                .realArgs((Map<Integer, Object>) request.get("realArgs"))
                .document(run[1])
                .endpoint(run[2])
                .owner(run[3])
                .method(run[4])
                .descriptor(run[5])
                .build();
    }

    // Where the request's settings ask the solve to be recorded, from whichever argument holds them
    static String recordingFile(final Map<Integer, Object> realArgs) {
        return realArgs.values()
                .stream()
                .map(a -> SolveOptions.of(a).option("jfr"))
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
    }

    @Override
    public void close() throws SQLException {
        pathsRead.clear();
        rows.close();
        walker = null;
    }

    // Indexes the class folders once, the application's class loader holding the libraries it runs with; the walker
    // then reads each handler's paths
    void load(final String dirsText, final ClassLoader app) throws IOException {
        if (walker != null) {
            return;
        }
        walker = Walker.ofFolderList(dirsText, app == null ? Libraries.NONE : Libraries.of(app));
        stamp = PathsStamp.ofFolderList(dirsText);
    }

    // The handler's method in the class folders loaded
    MethodNode handler(final HandlerCall call) throws IOException {
        final MethodNode m = walker.method(call.getOwner(), call.getMethod(), call.getDescriptor());
        if (m == null) {
            throw new IOException(String.format(Locale.ROOT, "%s.%s isn't in the class folders", call.getOwner(),
                    call.getMethod()));
        }
        return m;
    }

    List<PathTo> readPaths(final Path file) throws IOException, ClassNotFoundException {
        final long changed = Files.getLastModifiedTime(file).toMillis();
        final Object[] held = pathsRead.get(file.toString());
        if (held != null && (long) held[0] == changed) {
            return castPaths(held[1]);
        }
        final List<PathTo> paths = castPaths(PathsFile.read(file, stamp, InAppSolver.class.getClassLoader()));
        pathsRead.clear();
        pathsRead.put(file.toString(), new Object[] {changed, paths});
        return paths;
    }

    @SuppressWarnings("unchecked")
    private static List<PathTo> castPaths(final Object o) {
        return (List<PathTo>) o;
    }
}
