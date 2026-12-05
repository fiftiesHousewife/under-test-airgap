package io.github.fiftieshousewife.airgap.agent.routes;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.LocalStartFiles;
import io.github.fiftieshousewife.airgap.agent.OwnWork;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The routes an application registers, for the local-start loop's explorer: each route a framework lists once its
 * registry is complete, one JSON line each in {@code <report>-routes.jsonl}, each line once. Kept only in a start by
 * the local-start loop. Loaded by the bootstrap class loader, like {@link Gate}.
 */
public final class RegisteredRoutes {

    private static final OwnWork OWN_WORK = Gate.ownWork();
    private static final Set<String> WRITTEN = new HashSet<>();
    private static volatile File file;

    private RegisteredRoutes() {
    }

    /**
     * Starts keeping routes, for a start by the local-start loop.
     *
     * @param report the agent's report, which the routes go beside
     * @param run the kind of JVM: routes are kept only for {@code local-start}
     */
    public static void open(final Path report, final String run) {
        file = LocalStartFiles.beside(report, run, "routes");
        synchronized (WRITTEN) {
            WRITTEN.clear();
        }
    }

    /**
     * A Spring MVC {@code DispatcherServlet} has finished its {@code onRefresh}, so its handler mappings are complete.
     *
     * @param dispatcher the servlet
     */
    public static void springMvc(final Object dispatcher) {
        final File into = file;
        if (into == null || Gate.isDeciding()) {
            return;
        }
        OWN_WORK.starts();
        try {
            write(into, SpringMvcRoutes.of(dispatcher));
        } catch (IOException | RuntimeException unwritable) {
            // Routes the agent can't keep are left out: the explorer still follows the application's links.
        } finally {
            OWN_WORK.ends();
        }
    }

    static void write(final File into, final List<Route> routes) throws IOException {
        synchronized (WRITTEN) {
            try (OutputStream out = new FileOutputStream(into, true)) {
                for (final Route route : routes) {
                    if (WRITTEN.add(route.line())) {
                        out.write((route.line() + "\n").getBytes(StandardCharsets.UTF_8));
                    }
                }
            }
        }
    }
}
