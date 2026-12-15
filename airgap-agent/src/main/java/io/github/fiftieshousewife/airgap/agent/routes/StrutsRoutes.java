package io.github.fiftieshousewife.airgap.agent.routes;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The actions a Struts 2 or WebWork configuration has once its runtime configuration is rebuilt: each by its namespace
// and name, with the first action extension (.action unless set), for any HTTP method, with its fields (see
// StrutsModels). A name with one wildcard whose method is {1}, as in userAction_*, is expanded into each action method
// of its class; any other wildcard is kept as written.
final class StrutsRoutes {

    private static final String FRAMEWORK = "struts2";
    private static final String ANY = "*";
    private static final String BY_WILDCARD = "{1}";

    private final StrutsActions actions;
    private final String extension;

    private StrutsRoutes(final Object configuration) {
        final Object container = Members.call(configuration, "getContainer");
        this.actions = new StrutsActions(configuration, container);
        final Object set = Members.call(container, "getInstance", String.class, "struts.action.extension");
        final String first = set == null ? "action" : String.valueOf(set).split(",", -1)[0].trim();
        this.extension = first.isEmpty() ? "" : "." + first;
    }

    static List<Route> of(final Object configuration) {
        final StrutsRoutes reader = new StrutsRoutes(configuration);
        final List<Route> routes = new ArrayList<>();
        final Object runtime = Members.call(configuration, "getRuntimeConfiguration");
        Members.map(Members.call(runtime, "getActionConfigs")).forEach((namespace, named) -> Members.map(named)
                .values().forEach(action -> routes.addAll(reader.routesOf(String.valueOf(namespace), action))));
        return routes;
    }

    private List<Route> routesOf(final String namespace, final Object action) {
        final String name = String.valueOf(Members.call(action, "getName"));
        final String type = String.valueOf(Members.call(action, "getClassName"));
        final Object method = Members.call(action, "getMethodName");
        final Class<?> found = actions.classOf(type);
        if (found != null && isExpandable(name, method)) {
            return expanded(namespace, name, found);
        }
        final String owner = found == null ? type : found.getName();
        return Collections.singletonList(route(namespace, name, found).handler(handlerOf(name, owner, method)).build());
    }

    private List<Route> expanded(final String namespace, final String name, final Class<?> action) {
        final List<Route> routes = new ArrayList<>();
        for (final String each : StrutsActions.methodsOf(action)) {
            routes.add(route(namespace, name.replace(ANY, each), action).handler(action.getName() + "." + each)
                    .build());
        }
        return routes;
    }

    // The class and method an action calls; for a wildcard name not expanded, only its class
    private static String handlerOf(final String name, final String owner, final Object method) {
        if (name.contains(ANY)) {
            return owner;
        }
        return owner + "." + (method == null ? "execute" : method);
    }

    private static boolean isExpandable(final String name, final Object method) {
        return name.indexOf(ANY) >= 0 && name.indexOf(ANY) == name.lastIndexOf(ANY) && BY_WILDCARD.equals(method);
    }

    private Route.RouteBuilder route(final String namespace, final String name, final Class<?> action) {
        final String folder = namespace.endsWith("/") ? namespace.substring(0, namespace.length() - 1) : namespace;
        return Route.builder().framework(FRAMEWORK).method(ANY).path(folder + "/" + name + extension)
                .fields(action == null ? Collections.<String>emptyList() : StrutsModels.fieldsOf(action));
    }
}
