package io.github.fiftieshousewife.airgap.testbench.explore.paths.run;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import lombok.Value;

// A JSON value as the type a parameter wants, as a JSON library reads it: a number from a number or a number's text,
// a text from any plain value, and a JSON library's own element made from the value's JSON
final class Conversions {

    private static final Map<Class<?>, Function<String, Object>> FROM_TEXT = fromText();
    private static final Map<String, Parser> BY_PREFIX = parsers();

    private Conversions() {
    }

    static Object to(final Object json, final Class<?> type, final ClassLoader loader) throws RunFailed {
        if (json == null || type.isInstance(json)) {
            return json;
        }
        if (FROM_TEXT.containsKey(type)) {
            return plain(json, type);
        }
        if (type == String.class) {
            return String.valueOf(json);
        }
        return parsed(json, type, loader);
    }

    private static Object plain(final Object json, final Class<?> type) throws RunFailed {
        try {
            return FROM_TEXT.get(type).apply(String.valueOf(json));
        } catch (final NumberFormatException wrong) {
            throw new RunFailed(wrong);
        }
    }

    // A JSON library's element, made by the library on the application's class path
    private static Object parsed(final Object json, final Class<?> type, final ClassLoader loader) throws RunFailed {
        for (final Map.Entry<String, Parser> parser : BY_PREFIX.entrySet()) {
            if (type.getName().startsWith(parser.getKey())) {
                return parsedBy(parser.getValue(), JsonWriting.of(json), loader);
            }
        }
        throw new RunFailed(String.format(Locale.ROOT, "no %s from %s", type.getName(), json));
    }

    private static Object parsedBy(final Parser parser, final String text, final ClassLoader loader)
            throws RunFailed {
        try {
            final Class<?> owner = Class.forName(parser.getOwner(), true, loader);
            final Object on = parser.isOnAnObject() ? owner.getConstructor().newInstance() : null;
            return owner.getMethod(parser.getMethod(), String.class).invoke(on, text);
        } catch (ReflectiveOperationException | IllegalArgumentException unparsed) {
            throw new RunFailed(unparsed);
        }
    }

    private static Map<Class<?>, Function<String, Object>> fromText() {
        final Map<Class<?>, Function<String, Object>> kinds = new HashMap<>();
        kinds.put(int.class, text -> new BigDecimal(text).intValueExact());
        kinds.put(Integer.class, text -> new BigDecimal(text).intValueExact());
        kinds.put(long.class, text -> new BigDecimal(text).longValueExact());
        kinds.put(Long.class, text -> new BigDecimal(text).longValueExact());
        kinds.put(double.class, Double::valueOf);
        kinds.put(Double.class, Double::valueOf);
        kinds.put(BigDecimal.class, BigDecimal::new);
        kinds.put(boolean.class, Boolean::valueOf);
        kinds.put(Boolean.class, Boolean::valueOf);
        return kinds;
    }

    private static Map<String, Parser> parsers() {
        final Map<String, Parser> parsers = new HashMap<>();
        parsers.put("com.google.gson.Json", new Parser("com.google.gson.JsonParser", "parseString", false));
        parsers.put("com.fasterxml.jackson.databind.",
                new Parser("com.fasterxml.jackson.databind.ObjectMapper", "readTree", true));
        return parsers;
    }

    // A JSON library's parse of text: a static method, or one on an object made with no arguments
    @Value
    private static class Parser {

        String owner;
        String method;
        boolean onAnObject;
    }
}
