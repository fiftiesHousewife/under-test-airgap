package io.github.fiftieshousewife.airgap.agent.routes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

// The routes a servlet container lists once a servlet starts (Servlet 3.0 and later): each servlet's mappings, from
// web.xml, @WebServlet and code alike, for any HTTP method. A container adds no servlet after the first starts, so the
// list is complete. The context root's mapping, "", is written as "/"; a mapping with a wildcard is kept as written.
// The container's own servlets, for JSPs and static files, are left out: they are no route of the application's.
final class ServletRoutes {

    private static final String FRAMEWORK = "servlet";
    private static final String ANY = "*";
    private static final List<String> CONTAINERS = Arrays.asList("org.apache.catalina.", "org.apache.jasper.",
            "org.eclipse.jetty.", "org.mortbay.", "io.undertow.", "weblogic.", "com.ibm.ws.", "org.glassfish.");

    private ServletRoutes() {
    }

    static List<Route> of(final Object config) {
        final Object context = Members.call(config, "getServletContext");
        final List<Route> routes = new ArrayList<>();
        for (final Object registration : Members.map(Members.call(context, "getServletRegistrations")).values()) {
            routes.addAll(routesOf(registration));
        }
        routes.sort(Comparator.comparing(Route::getPath));
        return routes;
    }

    private static List<Route> routesOf(final Object registration) {
        final String handler = handlerOf(registration);
        final List<Route> routes = new ArrayList<>();
        if (CONTAINERS.stream().noneMatch(handler::startsWith)) {
            for (final Object mapping : Members.collection(Members.call(registration, "getMappings"))) {
                final String path = String.valueOf(mapping);
                routes.add(Route.builder().framework(FRAMEWORK).method(ANY).path(path.isEmpty() ? "/" : path)
                        .handler(handler).build());
            }
        }
        return routes;
    }

    // The servlet's class, or its name for a JSP mapped as a servlet, which has no class
    private static String handlerOf(final Object registration) {
        final Object type = Members.call(registration, "getClassName");
        return String.valueOf(type != null ? type : Members.call(registration, "getName"));
    }
}
