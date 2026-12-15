package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

// The routes a Spring MVC DispatcherServlet has once its onRefresh ends: each annotated handler method, from every
// handler mapping that lists its handler methods, by each path and HTTP method it maps; and each path an XML or bean
// name mapping lists, for any HTTP method. Only the lists are read: no mapping is asked to match a request.
final class SpringMvcRoutes {

    private static final String FRAMEWORK = "spring-mvc";
    private static final String ANY = "*";

    private SpringMvcRoutes() {
    }

    static List<Route> of(final Object dispatcher) {
        final List<Route> routes = new ArrayList<>();
        for (final Object mapping : Members.collection(Members.call(dispatcher, "getHandlerMappings"))) {
            Members.map(Members.call(mapping, "getHandlerMethods"))
                    .forEach((info, handler) -> routes.addAll(annotated(info, handler)));
            Members.map(Members.call(mapping, "getHandlerMap"))
                    .forEach((path, handler) -> routes.add(byUrl(String.valueOf(path), handler)));
        }
        return routes;
    }

    private static List<Route> annotated(final Object info, final Object handler) {
        final Object method = Members.call(handler, "getMethod");
        final List<Route> routes = new ArrayList<>();
        for (final String path : texts(patterns(info))) {
            for (final String verb : methods(info)) {
                final Route.RouteBuilder route = Route.builder().framework(FRAMEWORK).method(verb).path(path)
                        .selectors(texts(Members.call(Members.call(info, "getParamsCondition"), "getExpressions")));
                if (method instanceof Method) {
                    route.fields(HandlerFields.of((Method) method)).handler(nameOf((Method) method));
                    RequestBodies.of((Method) method).ifPresent(body -> route.jsonBody(true).bodyFields(body));
                }
                routes.add(route.build());
            }
        }
        return routes;
    }

    // The paths a mapping maps: getPatternValues from Spring 5.3, else the patterns condition of earlier versions
    private static Object patterns(final Object info) {
        final Object values = Members.call(info, "getPatternValues");
        return values != null ? values : Members.call(Members.call(info, "getPatternsCondition"), "getPatterns");
    }

    private static List<String> methods(final Object info) {
        final List<String> methods = texts(Members.call(Members.call(info, "getMethodsCondition"), "getMethods"));
        if (methods.isEmpty()) {
            methods.add(ANY);
        }
        return methods;
    }

    private static Route byUrl(final String path, final Object handler) {
        final String name = handler instanceof String ? (String) handler : handler.getClass().getName();
        return Route.builder().framework(FRAMEWORK).method(ANY).path(path).handler(name).build();
    }

    private static String nameOf(final Method method) {
        return method.getDeclaringClass().getName() + "." + method.getName();
    }

    private static List<String> texts(final Object values) {
        final Collection<String> sorted = new TreeSet<>();
        Members.collection(values).forEach(value -> sorted.add(String.valueOf(value)));
        return new ArrayList<>(sorted);
    }
}
