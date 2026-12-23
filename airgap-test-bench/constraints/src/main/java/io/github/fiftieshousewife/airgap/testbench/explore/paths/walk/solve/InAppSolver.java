package io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve;

import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.Walker;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.BodySlots;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.Declarations;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.HandlerCall;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.body.PathSlots;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.classes.Libraries;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.rows.DbRows;
import io.github.fiftieshousewife.airgap.testbench.explore.paths.walk.solve.reflect.Reflections;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Collections;
import java.util.List;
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

    /**
     * @param folders the application's class folders, separated by white space
     * @param app the application's class loader, which holds the libraries it runs with
     * @return a solver of the classes in the folders, indexed once for every handler solved with it
     * @throws IOException if a class folder can't be read
     */
    public static InAppSolver loaded(final String folders, final ClassLoader app) throws IOException {
        final InAppSolver lasting = new InAppSolver();
        lasting.load(folders, app);
        return lasting;
    }

    /**
     * @return the solver of the handler the call names, its graph read, these classes left open when it closes
     * @throws IOException if the classes hold no such handler
     */
    public GraphSolve solve(final HandlerCall call) throws IOException {
        final List<MethodNode> declared = Declarations.of(walker::node, call.getOwner(), handler(call));
        final int slot = BodySlots.of(declared, call.getDescriptor());
        final Solve solve = new Solve(this, call.toBuilder()
                .realArgs(Collections.singletonMap(slot, "{}"))
                .build());
        solve.forgetEarlierSolves();
        solve.bodyAt = slot;
        return new GraphSolve(this, solve, PathSlots.of(declared, call.getDescriptor()));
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
