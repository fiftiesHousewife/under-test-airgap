package io.github.fiftieshousewife.airgap.agent.spring;

import io.github.fiftieshousewife.airgap.agent.Gate;
import io.github.fiftieshousewife.airgap.agent.Json;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Type;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

/**
 * What an application parses each answer into, noted for the local-start loop's stand-in servers: for each request
 * Spring's {@code RestTemplate} sends, its method, its URL and the type its message converters read the answer into,
 * as {@code List<com.example.Rate>}. Noted only in a start by the local-start loop, one JSON line each, in the file
 * beside the report named {@code <report>-parsed.jsonl}. Read through the request's own objects, by reflection, since
 * the agent is built without Spring; a request whose type can't be found is left out. Loaded by the bootstrap class
 * loader, like {@link Gate}.
 */
public final class ParsedAnswers {

    private static final String LOCAL_START = "local-start";
    private static volatile File file;

    private ParsedAnswers() {
    }

    /**
     * Starts noting, for a start by the local-start loop.
     *
     * @param report the report's path
     * @param run the kind of JVM: notes are kept only for {@code local-start}
     */
    public static void open(final Path report, final String run) {
        final Path name = report.getFileName();
        if (LOCAL_START.equals(run) && name != null) {
            file = report.resolveSibling(name.toString().replaceFirst("\\.jsonl$", "") + "-parsed.jsonl").toFile();
        }
    }

    /**
     * {@code RestTemplate} is sending a request.
     *
     * @param arguments its {@code doExecute}'s arguments: among them the URL, the method and the answer's extractor
     */
    public static void restTemplate(final Object... arguments) {
        final File into = file;
        if (into == null || Gate.isDeciding() || arguments == null) {
            return;
        }
        Gate.decidingStarts();
        try {
            note(into, arguments);
        } catch (IOException | RuntimeException unknown) {
            // A request the agent can't read is left out: its answer stays the stand-in server's default.
            unknown.getClass();
        } finally {
            Gate.decidingEnds();
        }
    }

    private static void note(final File into, final Object... arguments) throws IOException {
        final Object url = named(URI.class.getName(), arguments);
        final Object method = named("HttpMethod", arguments);
        final String type = typeAmong(arguments);
        if (url != null && method != null && type != null) {
            write(into, new Json().field("method", String.valueOf(method)).field("url", String.valueOf(url))
                    .field("type", type).toString());
        }
    }

    // The first argument whose class's name ends so, or null
    private static Object named(final String ending, final Object... arguments) {
        for (final Object argument : arguments) {
            if (argument != null && argument.getClass().getName().endsWith(ending)) {
                return argument;
            }
        }
        return null;
    }

    // The answer's type, from the first argument that holds one: the extractor, or the callback, which has the same
    private static String typeAmong(final Object... arguments) {
        for (final Object argument : arguments) {
            final String type = argument == null ? null : answerType(argument, 0);
            if (type != null) {
                return type;
            }
        }
        return null;
    }

    // The type an extractor reads the answer into: its responseType, or its delegate's, as ResponseEntity's has
    private static String answerType(final Object extractor, final int depth) {
        final Object type = field(extractor, "responseType");
        if (type instanceof Type) {
            return ((Type) type).getTypeName();
        }
        final Object delegate = field(extractor, "delegate");
        return delegate == null || depth > 2 ? null : answerType(delegate, depth + 1);
    }

    // Reads Spring's own extractor's field, which has no getter, and changes nothing
    private static Object field(final Object owner, final String name) {
        for (Class<?> type = owner.getClass(); type != null; type = type.getSuperclass()) {
            try {
                final Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field.get(owner);
            } catch (NoSuchFieldException notHere) {
                // Looked for in its parent next.
                notHere.getClass();
            } catch (IllegalAccessException | RuntimeException closed) {
                return null;
            }
        }
        return null;
    }

    private static synchronized void write(final File into, final String line) throws IOException {
        try (OutputStream out = new FileOutputStream(into, true)) {
            out.write((line + "\n").getBytes(StandardCharsets.UTF_8));
        }
    }
}
