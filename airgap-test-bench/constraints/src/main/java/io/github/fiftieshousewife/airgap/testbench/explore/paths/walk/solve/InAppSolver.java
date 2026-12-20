package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.PathTo;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.Makers;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflections;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The solver inside the application: given a request for a handler, the body the handler's rules allow. The hook loads
 * it in a class loader of its own and keeps it from one request to the next, with the classes it has read, the paths
 * files it has read, the stand-in database's connection and what reflection found; each request is solved afresh.
 */
public final class InAppSolver implements Function<Map<String, Object>, String>, AutoCloseable {

    final DbRows rows = new DbRows(() -> this.walker);
    final Makers writers = new Makers(rows);
    final Reflections reflections = new Reflections();
    Walker walker;
    private final Map<String, Object[]> pathsRead = new HashMap<>();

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
    @SuppressWarnings("unchecked")
    public String apply(final Map<String, Object> request) {
        try {
            load((String) request.get("dirsText"));
            rows.open((String) request.get("db"));
            final String[] run = (String[]) request.get("run");
            final HandlerCall call = HandlerCall.builder()
                    .app((ClassLoader) request.get("app"))
                    .self(request.get("self"))
                    .realArgs((Map<Integer, Object>) request.get("realArgs"))
                    .document(run[1])
                    .endpoint(run[2])
                    .owner(run[3])
                    .method(run[4])
                    .descriptor(run[5])
                    .build();
            return new Solve(this, call, (PrintStream) request.get("out")).run();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void close() throws SQLException {
        pathsRead.clear();
        rows.close();
        walker = null;
    }

    // Indexes the class folders once; the walker then reads each handler's paths
    private void load(final String dirsText) throws IOException {
        if (walker != null) {
            return;
        }
        walker = Walker.ofFolderList(dirsText);
    }

    List<PathTo> readPaths(final Path file) throws IOException, ClassNotFoundException {
        final long changed = Files.getLastModifiedTime(file).toMillis();
        final Object[] held = pathsRead.get(file.toString());
        if (held != null && (long) held[0] == changed) {
            return castPaths(held[1]);
        }
        final List<PathTo> paths = readPathsNow(file);
        pathsRead.clear();
        pathsRead.put(file.toString(), new Object[] {changed, paths});
        return paths;
    }

    @SuppressWarnings("unchecked")
    private static List<PathTo> castPaths(final Object o) {
        return (List<PathTo>) o;
    }

    @SuppressWarnings("unchecked")
    @SuppressFBWarnings(value = "OBJECT_DESERIALIZATION",
            justification = "Reads the paths file the walk wrote for this run, in the test bench's own folder")
    private static List<PathTo> readPathsNow(final Path file) throws IOException, ClassNotFoundException {
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(Files.newInputStream(file))) {
            @Override
            protected Class<?> resolveClass(final ObjectStreamClass d) throws IOException, ClassNotFoundException {
                try {
                    return Class.forName(d.getName(), false, InAppSolver.class.getClassLoader());
                } catch (ClassNotFoundException e) {
                    return super.resolveClass(d);
                }
            }
        }) {
            return (List<PathTo>) in.readObject();
        }
    }
}
