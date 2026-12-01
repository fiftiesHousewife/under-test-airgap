package io.github.fiftieshousewife.airgap.localstart.answers;

import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Builds an answer for each type an application parses its answers into, in a JVM of its own: on the application's
 * class path, so with its own classes and its own Jackson 2, and under the agent, so nothing the application's
 * classes do reaches anything. Reads one type a line, as Java writes generic types ({@code java.util.List<x.Rate>});
 * writes one JSON line for each type it built an answer for: {@code {"type", "content_type", "body"}}. A type read as
 * text gets plain text; one it can't load, or can't build JSON for that reads back, is left out.
 */
public final class JacksonAnswers {

    private JacksonAnswers() {
    }

    /**
     * @param arguments the file of types, and the file to write the answers to
     * @throws IOException if either file can't be read or written
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The loop's own files, in the build folder")
    public static void main(final String... arguments) throws IOException {
        final Path types = Paths.get(arguments[0]);
        final List<String> lines = new ArrayList<>();
        final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
        for (final String type : Files.readAllLines(types, StandardCharsets.UTF_8)) {
            final Map<String, String> answer = answerFor(mapper, type.trim());
            if (answer != null) {
                lines.add(mapper.writeValueAsString(answer));
            }
        }
        Files.write(Paths.get(arguments[1]), lines, StandardCharsets.UTF_8);
    }

    // Returns the answer for one type, or null if none could be built
    static Map<String, String> answerFor(final ObjectMapper mapper, final String type) {
        final JavaType parsed;
        try {
            parsed = mapper.getTypeFactory().constructFromCanonical(type);
        } catch (IllegalArgumentException unloadable) {
            return null;
        }
        if (CharSequence.class.isAssignableFrom(parsed.getRawClass()) || parsed.getRawClass() == byte[].class) {
            return answer(type, "text/plain", "text");
        }
        final JsonNode body = new JsonSamples(mapper).of(parsed);
        return body == null ? null : answer(type, "application/json", body.toString());
    }

    private static Map<String, String> answer(final String type, final String contentType, final String body) {
        final Map<String, String> answer = new LinkedHashMap<>();
        answer.put("type", type);
        answer.put("content_type", contentType);
        answer.put("body", body);
        return answer;
    }
}
