package io.github.fiftieshousewife.airgap.agent.spring;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;

// Reads an HTTP client's own objects, which the agent is built without: a field, though it has no getter, or what a
// method with no arguments returns. Changes nothing; anything that can't be read is null.
final class Reflected {

    private static final List<String> JACKSONS = Arrays.asList("Jackson2Http", "JacksonJson", "JacksonDecoder");

    private Reflected() {
    }

    static Object field(final Object owner, final String name) {
        for (Class<?> type = owner == null ? null : owner.getClass(); type != null; type = type.getSuperclass()) {
            final Field field = declared(type, name);
            if (field != null) {
                return read(field, owner);
            }
        }
        return null;
    }

    private static Field declared(final Class<?> type, final String name) {
        try {
            return type.getDeclaredField(name);
        } catch (NoSuchFieldException notHere) {
            return null;
        }
    }

    private static Object read(final Field field, final Object owner) {
        try {
            field.setAccessible(true);
            return field.get(owner);
        } catch (IllegalAccessException | RuntimeException closed) {
            return null;
        }
    }

    @SuppressFBWarnings(value = "DP_DO_INSIDE_DO_PRIVILEGED",
            justification = "The agent reads a client's own objects; no security manager is involved since Java 17")
    static Object call(final Object owner, final String name) {
        if (owner == null) {
            return null;
        }
        try {
            final Method method = owner.getClass().getMethod(name);
            method.setAccessible(true);
            return method.invoke(owner);
        } catch (ReflectiveOperationException | RuntimeException closed) {
            return null;
        }
    }

    // A type's name, as Java writes it: of a Type itself, or of a holder such as Spring's ParameterizedTypeReference
    static String typeName(final Object type) {
        final Object held = type instanceof Type ? type : call(type, "getType");
        return held instanceof Type ? ((Type) held).getTypeName() : null;
    }

    // The JSON library that reads an answer, from the first of a client's converters or decoders that names one
    static String parser(final Iterable<?> readers) {
        for (final Object reader : readers) {
            final String named = reader == null ? "" : parserNamedIn(reader.getClass().getName());
            if (!named.isEmpty()) {
                return named;
            }
        }
        return "";
    }

    private static String parserNamedIn(final String className) {
        if (className.contains("Gson")) {
            return "gson";
        }
        return JACKSONS.stream().anyMatch(className::contains) ? "jackson" : "";
    }
}
