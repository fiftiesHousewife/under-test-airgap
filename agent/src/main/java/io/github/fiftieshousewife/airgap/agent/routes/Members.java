package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

// What a framework's public method returns, read by reflection, since the agent is built without the framework; null
// where the method is missing or fails. Changes nothing.
final class Members {

    private Members() {
    }

    // The first public method by that name with as many parameters, looked up on a public type the owner's class is,
    // extends or implements, since a framework's object is often of a class that isn't public behind a public interface
    static Object call(final Object owner, final String name, final Object... arguments) {
        if (owner == null) {
            return null;
        }
        for (final Class<?> type : publicTypes(owner.getClass())) {
            final Method method = find(type, name, arguments.length);
            if (method != null) {
                return invoke(owner, method, arguments);
            }
        }
        return null;
    }

    private static Method find(final Class<?> type, final String name, final int parameters) {
        for (final Method method : type.getMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == parameters) {
                return method;
            }
        }
        return null;
    }

    private static Set<Class<?>> publicTypes(final Class<?> type) {
        final Set<Class<?>> types = new LinkedHashSet<>();
        for (Class<?> each = type; each != null; each = each.getSuperclass()) {
            types.add(each);
            addInterfaces(each, types);
        }
        types.removeIf(each -> !Modifier.isPublic(each.getModifiers()));
        return types;
    }

    private static void addInterfaces(final Class<?> type, final Set<Class<?>> types) {
        for (final Class<?> each : type.getInterfaces()) {
            if (types.add(each)) {
                addInterfaces(each, types);
            }
        }
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
    private static Object invoke(final Object owner, final Method method, final Object... arguments) {
        try {
            return method.invoke(owner, arguments);
        } catch (ReflectiveOperationException | RuntimeException failed) {
            return null;
        }
    }

    static Collection<?> collection(final Object value) {
        return value instanceof Collection ? (Collection<?>) value : Collections.emptyList();
    }

    static Map<?, ?> map(final Object value) {
        return value instanceof Map ? (Map<?, ?>) value : Collections.emptyMap();
    }
}
