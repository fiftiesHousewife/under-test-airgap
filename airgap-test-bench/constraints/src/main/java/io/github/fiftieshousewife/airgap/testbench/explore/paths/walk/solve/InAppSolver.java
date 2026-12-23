package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Libraries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflections;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Locale;
import org.objectweb.asm.tree.MethodNode;

/**
 * What a solve keeps from one create to the next: the application's classes, indexed once, the stand-in database's
 * connection, and what reflection found.
 */
public final class InAppSolver implements AutoCloseable {

    final DbRows rows = new DbRows(() -> this.walker);
    final Reflections reflections = new Reflections();
    Walker walker;

    /** A solver that reads the classes in the folders it is loaded with. */
    public InAppSolver() {
        this(null);
    }

    InAppSolver(final Walker walker) {
        this.walker = walker;
    }

    @Override
    public void close() throws SQLException {
        rows.close();
        walker = null;
    }

    // Indexes the class folders once, the application's class loader holding the libraries it runs with
    void load(final String dirsText, final ClassLoader app) throws IOException {
        if (walker != null) {
            return;
        }
        walker = Walker.ofFolderList(dirsText, app == null ? Libraries.NONE : Libraries.of(app));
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
}
