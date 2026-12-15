package io.github.fiftieshousewife.airgap.agent.routes;

import java.lang.annotation.Annotation;
import java.lang.reflect.Method;

// An annotation's attribute, read by its name, since the agent is built without the framework that declares it
final class Annotations {

    private Annotations() {
    }

    // The attribute as text, or an empty string where it is missing, unset or not text
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
    static String text(final Annotation annotation, final String attribute) {
        try {
            final Method read = annotation.annotationType().getMethod(attribute);
            final Object value = read.invoke(annotation);
            return value instanceof String ? (String) value : "";
        } catch (ReflectiveOperationException | RuntimeException missing) {
            return "";
        }
    }
}
