package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.annotation.Annotation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeSet;

// The JSON body a Spring handler method reads, through a parameter marked @RequestBody: the properties of its class,
// each field the application's own classes declare and each property they have a setter for. A body of a framework's
// type, such as a String or a Map, has none. Annotations are read by their names, since the agent is built without
// Spring.
final class RequestBodies {

    private static final String REQUEST_BODY = "org.springframework.web.bind.annotation.RequestBody";

    private RequestBodies() {
    }

    // The body's properties, if the handler reads a body
    static Optional<List<String>> of(final Method handler) {
        for (final Parameter parameter : handler.getParameters()) {
            if (isBody(parameter)) {
                return Optional.of(properties(parameter.getType()));
            }
        }
        return Optional.empty();
    }

    private static boolean isBody(final Parameter parameter) {
        for (final Annotation each : parameter.getAnnotations()) {
            if (each.annotationType().getName().equals(REQUEST_BODY)) {
                return true;
            }
        }
        return false;
    }

    private static List<String> properties(final Class<?> body) {
        final TreeSet<String> names = new TreeSet<>();
        if (HandlerFields.isApplicationClass(body)) {
            names.addAll(HandlerFields.setters(body));
            for (Class<?> type = body; type != null && HandlerFields.isApplicationClass(type);
                    type = type.getSuperclass()) {
                addFields(type, names);
            }
        }
        return new ArrayList<>(names);
    }

    private static void addFields(final Class<?> type, final TreeSet<String> names) {
        for (final Field field : type.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) && !field.isSynthetic()) {
                names.add(field.getName());
            }
        }
    }
}
