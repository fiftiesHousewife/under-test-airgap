package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// The classes behind a Struts 2 configuration's actions: a class name, or a Spring bean's id, which the
// configuration's object factory resolves as the Spring plugin does; and the methods of a class an action can call:
// public, taking nothing, returning a result's name, declared by the application's own classes, and neither a getter
// nor toString.
final class StrutsActions {

    private static final List<String> FACTORIES = Arrays.asList("com.opensymphony.xwork2.ObjectFactory",
            "org.apache.struts2.ObjectFactory", "com.opensymphony.xwork.ObjectFactory");

    private final ClassLoader loader;
    private final Object factory;

    StrutsActions(final Object configuration, final Object container) {
        this.loader = configuration.getClass().getClassLoader();
        Object found = null;
        for (final String name : FACTORIES) {
            final Class<?> type = load(name);
            found = found == null && type != null ? Members.call(container, "getInstance", type) : found;
        }
        this.factory = found;
    }

    // The action's class; for a class Spring made to add behaviour, such as security checks, the application's own
    Class<?> classOf(final String name) {
        final Object resolved = Members.call(factory, "getClassInstance", name);
        Class<?> type = resolved instanceof Class ? (Class<?>) resolved : load(name);
        while (type != null && type.getName().contains("$$")) {
            type = type.getSuperclass();
        }
        return type;
    }

    static List<String> methodsOf(final Class<?> action) {
        final List<String> methods = new ArrayList<>();
        for (final Method method : action.getMethods()) {
            if (isAction(method)) {
                methods.add(method.getName());
            }
        }
        methods.sort(String::compareTo);
        return methods;
    }

    private static boolean isAction(final Method method) {
        return method.getParameterCount() == 0 && method.getReturnType() == String.class
                && !Modifier.isStatic(method.getModifiers()) && isApplications(method);
    }

    private static boolean isApplications(final Method method) {
        return !method.getName().startsWith("get") && !"toString".equals(method.getName())
                && HandlerFields.isApplicationClass(method.getDeclaringClass());
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
    private Class<?> load(final String name) {
        try {
            return Class.forName(name, false, loader);
        } catch (ClassNotFoundException | LinkageError | RuntimeException missing) {
            return null;
        }
    }
}
