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
import java.util.function.Function;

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
        keep(dispatcher, SpringMvcRoutes::of);
    }

    /**
     * A servlet has started, so its container has every servlet registered.
     *
     * @param config the servlet's {@code ServletConfig}
     */
    public static void servlets(final Object config) {
        keep(config, ServletRoutes::of);
    }

    /**
     * A Struts 2 or WebWork configuration has rebuilt its runtime configuration, so its actions are complete.
     *
     * @param configuration the {@code DefaultConfiguration}
     */
    public static void struts(final Object configuration) {
        keep(configuration, StrutsRoutes::of);
    }

    /**
     * A Struts 1 {@code ActionServlet} has started, so every module's actions are complete.
     *
     * @param servlet the {@code ActionServlet}, whose servlet context holds each module
     */
    public static void struts1(final Object servlet) {
        keep(servlet, Struts1Routes::of);
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // nothing the agent writes may fail the application
    private static void keep(final Object source, final Function<Object, List<Route>> routes) {
        final File into = file;
        if (into == null || Gate.isDeciding()) {
            return;
        }
        OWN_WORK.starts();
        try {
            write(into, routes.apply(source));
        } catch (IOException | RuntimeException unwritable) {
            // Routes the agent can't keep are left out: the explorer still follows the application's links.
        } finally {
            OWN_WORK.ends();
        }
    }

    static void write(final File into, final List<Route> routes) throws IOException {
        synchronized (WRITTEN) {
            try (OutputStream out = new FileOutputStream(into, !WRITTEN.isEmpty())) {
                for (final Route route : routes) {
                    if (WRITTEN.add(route.line())) {
                        out.write((route.line() + "\n").getBytes(StandardCharsets.UTF_8));
                    }
                }
            }
        }
    }
}
