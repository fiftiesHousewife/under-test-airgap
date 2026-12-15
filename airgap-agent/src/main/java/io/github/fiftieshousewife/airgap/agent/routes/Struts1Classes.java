package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The classes behind Struts 1's actions: a form bean's fields, its dynamic properties or its class's own setters; and a
// DispatchAction's methods, each public, taking the mapping, form, request and response and returning a forward, and
// declared by the application's own classes, other than execute. A MappingDispatchAction, LookupDispatchAction or
// EventDispatchAction chooses its method otherwise, so has none.
final class Struts1Classes {

    private static final String DISPATCH = "org.apache.struts.actions.DispatchAction";
    private static final String FORWARD = "org.apache.struts.action.ActionForward";
    private static final int DISPATCH_PARAMETERS = 4;

    private final ClassLoader loader;

    Struts1Classes(final ClassLoader loader) {
        this.loader = loader;
    }

    List<String> formFields(final Object form) {
        final Object properties = Members.call(form, "findFormPropertyConfigs");
        final List<String> fields = new ArrayList<>();
        for (final Object property : properties instanceof Object[] ? (Object[]) properties : new Object[0]) {
            fields.add(String.valueOf(Members.call(property, "getName")));
        }
        final Class<?> type = load(Members.call(form, "getType"));
        if (fields.isEmpty() && type != null) {
            fields.addAll(HandlerFields.setters(type));
        }
        return fields;
    }

    List<String> dispatchMethods(final String action) {
        final Class<?> type = load(action);
        if (type == null || !DISPATCH.equals(frameworkParent(type))) {
            return Collections.emptyList();
        }
        final List<String> methods = new ArrayList<>();
        for (final Method method : type.getMethods()) {
            if (isDispatched(method)) {
                methods.add(method.getName());
            }
        }
        methods.sort(String::compareTo);
        return methods;
    }

    private static String frameworkParent(final Class<?> type) {
        Class<?> parent = type.getSuperclass();
        while (parent != null && HandlerFields.isApplicationClass(parent)) {
            parent = parent.getSuperclass();
        }
        return parent == null ? "" : parent.getName();
    }

    private static boolean isDispatched(final Method method) {
        return method.getParameterCount() == DISPATCH_PARAMETERS && FORWARD.equals(method.getReturnType().getName())
                && isApplicationsOwn(method);
    }

    private static boolean isApplicationsOwn(final Method method) {
        return !"execute".equals(method.getName()) && HandlerFields.isApplicationClass(method.getDeclaringClass());
    }

    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
    private Class<?> load(final Object name) {
        if (name == null) {
            return null;
        }
        try {
            return Class.forName(String.valueOf(name), false, loader);
        } catch (ClassNotFoundException | LinkageError | RuntimeException missing) {
            return null;
        }
    }
}
