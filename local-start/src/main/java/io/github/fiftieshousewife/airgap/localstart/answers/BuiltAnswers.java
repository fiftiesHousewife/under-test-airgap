package io.github.fiftieshousewife.airgap.localstart.answers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds an answer for each type an application reads its answers into, in a JVM of its own: on the application's
 * class path, so with its own classes and JSON library, and under the agent, so nothing the application's classes do
 * reaches anything. Reads one request a line, {@code <parser>\t<type>}, the parser {@code jackson} (Jackson 2),
 * {@code jackson3}, {@code gson} or empty for whichever is there, in that order; writes one JSON line for each it
 * built an answer for: {@code {"type", "content_type", "body"}}, the type being the request's whole line. A type read
 * as text gets plain text; a library that isn't on the class path, or a type it can't build an answer for that reads
 * back, gives nothing. Jackson 3 needs Java 17, so on older JDKs it is never there.
 */
public final class BuiltAnswers {

    private static final String[][] BUILDERS = {
        {"jackson", "io.github.fiftieshousewife.airgap.localstart.answers.JacksonAnswers"},
        {"jackson3", "io.github.fiftieshousewife.airgap.localstart.answers.Jackson3Answers"},
        {"gson", "io.github.fiftieshousewife.airgap.localstart.answers.GsonAnswers"}};

    private BuiltAnswers() {
    }

    /**
     * @param arguments the file of requests, and the file to write the answers to
     * @throws IOException if either file can't be read or written
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own files, in the build folder")
    public static void main(final String... arguments) throws IOException {
        final Map<String, TypeAnswers> builders = available();
        final List<String> lines = new ArrayList<>();
        Files.readAllLines(Paths.get(arguments[0]), StandardCharsets.UTF_8).forEach(line -> {
            final String answered = answerLine(builders, line);
            if (answered != null) {
                lines.add(answered);
            }
        });
        Files.write(Paths.get(arguments[1]), lines, StandardCharsets.UTF_8);
    }

    // The JSON line for one request, "<parser>\t<type>" or "<type>", or null if no answer was built
    private static String answerLine(final Map<String, TypeAnswers> builders, final String line) {
        final String[] parserAndType = line.split("\t", 2);
        final boolean named = parserAndType.length == 2;
        final String[] answer = answer(builders, named ? parserAndType[0] : "", parserAndType[named ? 1 : 0]);
        return answer.length == 0 ? null : "{\"type\":" + quoted(line) + ",\"content_type\":" + quoted(answer[0])
                + ",\"body\":" + quoted(answer[1]) + "}";
    }

    // Each library's builder whose library is on the class path, in the order they are tried
    private static Map<String, TypeAnswers> available() {
        final Map<String, TypeAnswers> builders = new LinkedHashMap<>();
        for (final String[] builder : BUILDERS) {
            try {
                builders.put(builder[0], (TypeAnswers) Class.forName(builder[1]).getDeclaredConstructor()
                        .newInstance());
            } catch (ReflectiveOperationException | LinkageError absent) {
                // The application doesn't use this library.
                absent.getClass();
            }
        }
        return builders;
    }

    static String[] answer(final Map<String, TypeAnswers> builders, final String parser, final String type) {
        final TypeNames answer = TypeNames.parse(type).answer();
        final TypeAnswers named = builders.get(parser);
        final TypeAnswers chosen = named != null ? named : builders.values().stream().findFirst().orElse(null);
        return chosen == null ? new String[0] : chosen.answer(answer);
    }

    private static String quoted(final String text) {
        final StringBuilder out = new StringBuilder("\"");
        text.chars().forEach(c -> out.append(escaped((char) c)));
        return out.append('"').toString();
    }

    private static String escaped(final char c) {
        if (c == '"' || c == '\\') {
            return "\\" + c;
        }
        return c < 0x20 ? String.format("\\u%04x", (int) c) : String.valueOf(c);
    }
}
