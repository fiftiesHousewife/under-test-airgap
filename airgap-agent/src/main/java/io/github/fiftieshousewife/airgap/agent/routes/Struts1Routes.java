package io.github.fiftieshousewife.airgap.agent.routes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The actions a Struts 1 ActionServlet has once it has started: each module's, from the servlet context where Struts
// keeps them, at the module's prefix and the servlet's mapping (*.do or /do/*), for any HTTP method, its fields its
// form bean's. A DispatchAction is a route for each of its methods, chosen by the action's parameter (method=save).
final class Struts1Routes {

    private static final String FRAMEWORK = "struts1";
    private static final String MODULE = "org.apache.struts.action.MODULE";
    private static final String MODULE_PREFIXES = "org.apache.struts.globals.MODULE_MODULE_PREFIXES";
    private static final String MAPPING = "org.apache.struts.action.SERVLET_MAPPING";

    private final Object context;
    private final Struts1Classes classes;
    private final String mapping;

    private Struts1Routes(final Object servlet) {
        this.context = Members.call(servlet, "getServletContext");
        this.classes = new Struts1Classes(servlet.getClass().getClassLoader());
        final Object mapped = Members.call(context, "getAttribute", MAPPING);
        this.mapping = mapped == null ? "*.do" : String.valueOf(mapped);
    }

    static List<Route> of(final Object servlet) {
        final Struts1Routes reader = new Struts1Routes(servlet);
        final List<Route> routes = new ArrayList<>();
        for (final String prefix : reader.prefixes()) {
            final Object module = Members.call(reader.context, "getAttribute", MODULE + prefix);
            final Object actions = Members.call(module, "findActionConfigs");
            for (final Object action : actions instanceof Object[] ? (Object[]) actions : new Object[0]) {
                routes.addAll(reader.routesOf(module, prefix, action));
            }
        }
        return routes;
    }

    private List<String> prefixes() {
        final List<String> prefixes = new ArrayList<>(Collections.singletonList(""));
        final Object others = Members.call(context, "getAttribute", MODULE_PREFIXES);
        if (others instanceof String[]) {
            Collections.addAll(prefixes, (String[]) others);
        }
        return prefixes;
    }

    private List<Route> routesOf(final Object module, final String prefix, final Object action) {
        final Object type = Members.call(action, "getType");
        final Object form = Members.call(module, "findFormBeanConfig", Members.call(action, "getName"));
        final Route.RouteBuilder route = Route.builder().framework(FRAMEWORK).method("*")
                .path(address(prefix + Members.call(action, "getPath"))).fields(classes.formFields(form));
        final Object parameter = Members.call(action, "getParameter");
        final List<String> dispatched = dispatchedBy(type, parameter);
        if (dispatched.isEmpty()) {
            return Collections.singletonList(route.handler(type == null ? null : type + ".execute").build());
        }
        final List<Route> routes = new ArrayList<>();
        for (final String method : dispatched) {
            routes.add(route.clearSelectors().selector(parameter + "=" + method).handler(type + "." + method).build());
        }
        return routes;
    }

    // A DispatchAction's methods, chosen by the action's parameter; none for any other action
    private List<String> dispatchedBy(final Object type, final Object parameter) {
        if (type == null || parameter == null) {
            return Collections.emptyList();
        }
        return classes.dispatchMethods(String.valueOf(type));
    }

    // The address of an action's path under the servlet's mapping: an extension (*.do) or a folder (/do/*)
    private String address(final String path) {
        if (mapping.startsWith("*.")) {
            return path + mapping.substring(1);
        }
        return mapping.endsWith("/*") ? mapping.substring(0, mapping.length() - 2) + path : path;
    }
}
