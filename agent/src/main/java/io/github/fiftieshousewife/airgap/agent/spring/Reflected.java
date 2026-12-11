package io.github.fiftieshousewife.airgap.agent.spring;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agent.SuppressForbidden;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.List;

// Reads an HTTP client's own objects, which the agent is built without: a field, though it has no getter, or what a
// method with no arguments returns. Changes nothing; anything that can't be read is null.
final class Reflected {

    private static final List<String> JACKSON_2S = Arrays.asList("Jackson2Http", "JacksonDecoder");
    private static final List<String> JACKSON_3S = Arrays.asList("JacksonJsonHttp", "Jackson3Decoder");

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

    @SuppressForbidden("Reads a field of a client the application made, to tell what it sends; the agent's own work")
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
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
    @SuppressForbidden("Calls a getter of a client the application made, to tell what it sends; the agent's own work")
    @SuppressWarnings("PMD.AvoidCatchingGenericException") // the application's code may throw anything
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

    // The JSON library that reads an answer, from the first of a client's converters or decoders that names one:
    // Spring's MappingJackson2HttpMessageConverter or Feign's JacksonDecoder read with Jackson 2, Spring 7's
    // JacksonJsonHttpMessageConverter or Feign's Jackson3Decoder with Jackson 3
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
        if (JACKSON_3S.stream().anyMatch(className::contains)) {
            return "jackson3";
        }
        return JACKSON_2S.stream().anyMatch(className::contains) ? "jackson" : "";
    }
}
