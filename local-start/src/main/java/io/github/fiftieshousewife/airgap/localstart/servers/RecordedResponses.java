package io.github.fiftieshousewife.airgap.localstart.servers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.BaselineEntries;
import io.github.fiftieshousewife.airgap.localstart.json.JsonText;
import io.github.fiftieshousewife.airgap.localstart.json.JsonWriting;
import io.github.fiftieshousewife.airgap.localstart.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The answers a stand-in server gives one system, from {@code testing/airgap-stand-ins/<system id>.json}
 * ({@code schema/airgap-stand-in-responses.schema.json}): for each method and path, a status, a content type and a
 * body, given as JSON or as text, in {@link #FOLDER} under the build's root. A request with no recorded answer gets
 * {@link #DEFAULT}, an empty JSON object.
 */
public final class RecordedResponses {

    public static final String FOLDER = "testing/airgap-stand-ins";

    static final Answer DEFAULT = new Answer(200, "application/json", "{}");

    private static final List<String> KEYS = Arrays.asList("method", "path", "status", "content_type", "body");
    private static final int OK = 200;

    private final Map<String, Answer> answers;

    private RecordedResponses(final Map<String, Answer> answers) {
        this.answers = Collections.unmodifiableMap(answers);
    }

    /** One answer: a status, a content type and a body. */
    public static final class Answer {
        private final int status;
        private final String contentType;
        private final String body;

        Answer(final int status, final String contentType, final String body) {
            this.status = status;
            this.contentType = contentType;
            this.body = body;
        }

        int getStatus() {
            return status;
        }

        String getContentType() {
            return contentType;
        }

        String getBody() {
            return body;
        }
    }

    /**
     * @param root the build's root
     * @param system the system's id
     * @return the system's answers, or none if it has no file
     * @throws IOException if the file can't be read, or isn't right
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's own files, under its root")
    public static RecordedResponses read(final File root, final String system) throws IOException {
        final File file = new File(new File(root, FOLDER), system + ".json");
        if (!file.isFile()) {
            return new RecordedResponses(Collections.<String, Answer>emptyMap());
        }
        try {
            return parse(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
        } catch (IllegalArgumentException wrong) {
            throw new IOException(file + " isn't right: " + wrong.getMessage(), wrong);
        }
    }

    // text: the answers, as JSON
    static RecordedResponses parse(final String text) {
        final Map<?, ?> read = Values.object(JsonText.parse(text), "the answers");
        Values.onlyKnown(read, Collections.singletonList("responses"), "the answers");
        final Map<String, Answer> answers = new LinkedHashMap<>();
        for (final Object entry : Values.list(read, "responses")) {
            final Map<?, ?> response = Values.object(entry, "each of responses");
            Values.onlyKnown(response, KEYS, "each of responses");
            answers.put(key(Values.text(response, "method", "GET"), Values.text(response, "path", "/")),
                    answerOf(response));
        }
        return new RecordedResponses(answers);
    }

    private static Answer answerOf(final Map<?, ?> response) {
        final Object body = response.get("body");
        final boolean text = body instanceof String;
        return new Answer(Values.number(response, "status", OK),
                Values.text(response, "content_type", text ? "text/plain" : "application/json"),
                body == null ? "" : text ? (String) body : JsonWriting.of(body));
    }

    // The answers, by "METHOD path", in this format, for a person to read and copy
    static String written(final Map<String, Answer> answers) {
        final StringBuilder text = new StringBuilder("{\"responses\": [");
        String separator = "\n";
        for (final Map.Entry<String, Answer> each : answers.entrySet()) {
            final String[] methodAndPath = each.getKey().split(" ", 2);
            final Answer answer = each.getValue();
            final boolean json = answer.getContentType().contains("json");
            text.append(separator).append("  {\"method\": ").append(BaselineEntries.quoted(methodAndPath[0]))
                    .append(", \"path\": ").append(BaselineEntries.quoted(methodAndPath[1]))
                    .append(", \"content_type\": ").append(BaselineEntries.quoted(answer.getContentType()))
                    .append(", \"body\": ").append(json ? answer.getBody() : BaselineEntries.quoted(answer.getBody()))
                    .append('}');
            separator = ",\n";
        }
        return text.append("\n]}\n").toString();
    }

    static String key(final String method, final String path) {
        return method.toUpperCase(java.util.Locale.ROOT) + " " + path;
    }

    // Returns the recorded answer to a request, by method and path without its query, or null
    Answer answer(final String method, final String path) {
        return answers.get(key(method, path));
    }
}
