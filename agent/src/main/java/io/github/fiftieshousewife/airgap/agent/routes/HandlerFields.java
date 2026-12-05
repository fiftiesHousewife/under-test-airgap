package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

// The request fields a Spring handler method reads: each @RequestParam by its name, else the parameter's own name where
// the class was compiled with it; and, for a form object Spring binds the request to, each property it has a setter
// for, declared by the application's own classes. Annotations are read by their names, since the agent is built without
// Spring.
final class HandlerFields {

    private static final String SPRING_BIND = "org.springframework.web.bind.annotation.";
    private static final List<String> NOT_FIELDS = Arrays.asList("PathVariable", "RequestBody", "RequestHeader",
            "CookieValue", "RequestAttribute", "SessionAttribute");
    private static final List<String> FRAMEWORK_TYPES = Arrays.asList("java.", "javax.", "jakarta.",
            "org.springframework.", "com.opensymphony.", "org.apache.struts");

    private HandlerFields() {
    }

    static List<String> of(final Method handler) {
        final List<String> fields = new ArrayList<>();
        for (final Parameter parameter : handler.getParameters()) {
            fields.addAll(fieldsOf(parameter));
        }
        return fields;
    }

    private static List<String> fieldsOf(final Parameter parameter) {
        final Annotation param = annotation(parameter, "RequestParam");
        if (param != null) {
            return named(param, parameter);
        }
        if (isFormObject(parameter)) {
            return setters(parameter.getType());
        }
        return new ArrayList<>();
    }

    private static List<String> named(final Annotation param, final Parameter parameter) {
        final String name = Annotations.text(param, "name");
        final String value = name.isEmpty() ? Annotations.text(param, "value") : name;
        final List<String> named = new ArrayList<>();
        if (!value.isEmpty()) {
            named.add(value);
        } else if (parameter.isNamePresent()) {
            named.add(parameter.getName());
        }
        return named;
    }

    // An object Spring binds the request's fields to: a class of the application's own, not marked as anything else
    private static boolean isFormObject(final Parameter parameter) {
        return isApplicationClass(parameter.getType())
                && NOT_FIELDS.stream().noneMatch(name -> annotation(parameter, name) != null);
    }

    static boolean isApplicationClass(final Class<?> type) {
        return !type.isPrimitive() && !type.isArray() && !type.isInterface()
                && FRAMEWORK_TYPES.stream().noneMatch(type.getName()::startsWith);
    }

    static List<String> setters(final Class<?> form) {
        final List<String> fields = new ArrayList<>();
        for (final Method method : form.getMethods()) {
            if (isSetter(method)) {
                final String property = method.getName().substring(3);
                fields.add(property.substring(0, 1).toLowerCase(Locale.ROOT) + property.substring(1));
            }
        }
        fields.sort(String::compareTo);
        return fields;
    }

    private static boolean isSetter(final Method method) {
        return method.getName().length() > 3 && method.getName().startsWith("set") && method.getParameterCount() == 1
                && isApplicationsOwn(method);
    }

    private static boolean isApplicationsOwn(final Method method) {
        return !Modifier.isStatic(method.getModifiers()) && isApplicationClass(method.getDeclaringClass());
    }

    private static Annotation annotation(final Parameter parameter, final String simpleName) {
        for (final Annotation each : parameter.getAnnotations()) {
            if (each.annotationType().getName().equals(SPRING_BIND + simpleName)) {
                return each;
            }
        }
        return null;
    }
}
