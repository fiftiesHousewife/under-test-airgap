package io.github.fiftieshousewife.airgap.localstart.servers;

import io.github.fiftieshousewife.airgap.localstart.files.Fixtures;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import io.github.fiftieshousewife.airgap.shared.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The answers a stand-in server gives one system, from the adopted fixtures' {@code airgap/<system>/answers.json}, else
 * from {@code testing/airgap-stand-ins/<system id>.json}
 * ({@code schema/airgap-stand-in-responses.schema.json}): for each method and path, a status, a content type and a
 * body, given as JSON or as text. A request with no recorded answer gets
 * {@link #DEFAULT}, an empty JSON object.
 */
public final class RecordedResponses {

    public static final String FOLDER = Fixtures.OLD_ANSWERS;

    static final int OK = 200;
    static final Answer DEFAULT = new Answer(OK, "application/json", "{}");

    private static final List<String> KEYS = Arrays.asList("method", "path", "status", "content_type", "body");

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
     * @param fixtures where the system's answers are kept
     * @param system the system's id
     * @return the system's answers, or none if it has no file
     * @throws IOException if the file can't be read, or isn't right
     */
    public static RecordedResponses read(final Fixtures fixtures, final String system) throws IOException {
        final File file = fixtures.answers(system);
        if (!file.isFile()) {
            return new RecordedResponses(Collections.<String, Answer>emptyMap());
        }
        try {
            return parse(TextFiles.read(file));
        } catch (IllegalArgumentException wrong) {
            throw new IOException(file + " isn't right: " + wrong.getMessage(), wrong);
        }
    }

    // One JSON answer to GET path, as a stand-in server that serves one document has
    static RecordedResponses only(final String path, final String json) {
        return new RecordedResponses(Collections.singletonMap(key("GET", path), new Answer(OK, "application/json",
                json)));
    }

    // text: the answers, as JSON
    static RecordedResponses parse(final String text) {
        final Map<?, ?> read = Values.object(JsonText.parse(text), "the responses");
        Values.onlyKnown(read, Arrays.asList("responses", "accepted_by"), "the responses");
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
            text.append(separator).append("  {\"method\": ").append(JsonWriting.quoted(methodAndPath[0]))
                    .append(", \"path\": ").append(JsonWriting.quoted(methodAndPath[1]))
                    .append(", \"content_type\": ").append(JsonWriting.quoted(answer.getContentType()))
                    .append(", \"body\": ").append(json ? answer.getBody() : JsonWriting.quoted(answer.getBody()))
                    .append('}');
            separator = ",\n";
        }
        return text.append("\n]}\n").toString();
    }

    static String key(final String method, final String path) {
        return method.toUpperCase(Locale.ROOT) + " " + path;
    }

    // Returns the recorded answer to a request, by method and path without its query, or null
    Answer answer(final String method, final String path) {
        return answers.get(key(method, path));
    }
}
