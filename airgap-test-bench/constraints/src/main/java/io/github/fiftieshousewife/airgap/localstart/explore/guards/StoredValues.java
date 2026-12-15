package io.github.fiftieshousewife.airgap.localstart.explore.guards;

import io.github.fiftieshousewife.airgap.localstart.servers.SuppressForbidden;
import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

// A field's value as its column holds it: through the converter its @Convert names, jakarta's or javax's, as the
// persistence provider writes it, such as false kept as N; the value as it is where the field has none, or the
// converter fails
@SuppressForbidden("Makes the application's own converter, as the persistence provider itself does")
final class StoredValues {

    private static final List<String> CONVERTS = Arrays.asList("jakarta.persistence.Convert",
            "javax.persistence.Convert");

    private StoredValues() {
    }

    static Object of(final Field field, final Object value) {
        for (final Annotation each : field.getAnnotations()) {
            if (CONVERTS.contains(each.annotationType().getName())) {
                return converted(each, value);
            }
        }
        return value;
    }

    // Release 8 can't name InaccessibleObjectException, which setAccessible throws on JDK 9 and later
    @SuppressWarnings("PMD.AvoidCatchingGenericException")
    private static Object converted(final Annotation convert, final Object value) {
        try {
            final Class<?> converter = (Class<?>) convert.annotationType().getMethod("converter").invoke(convert);
            final Constructor<?> made = converter.getDeclaredConstructor();
            made.setAccessible(true);
            final Method write = converter.getMethod("convertToDatabaseColumn", Object.class);
            return write.invoke(made.newInstance(), value);
        } catch (ReflectiveOperationException | LinkageError | RuntimeException unusable) {
            return value;
        }
    }
}
