package io.github.fiftieshousewife.airgap.testbench.servers;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * A request the application sent, as the agent noted it in a start by the loop: its method, its URL, the type the
 * application reads its answer into, and the JSON library that reads it ({@code jackson}, {@code gson}, or empty if
 * the agent couldn't tell), in the file beside the report named {@code <report>-parsed.jsonl}.
 */
@SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The build's own files")
public final class ParsedRequest {

    private final String method;
    private final String url;
    private final String type;
    private final String parser;

    private ParsedRequest(final Map<?, ?> line) {
        this.method = Values.text(line, "method", "GET");
        this.url = Values.text(line, "url", "");
        this.type = Values.text(line, "type", "");
        this.parser = Values.text(line, "parser", "");
    }

    /**
     * @param report the start's report
     * @return the file of parsed requests beside it
     */
    public static File fileFor(final File report) {
        return new File(report.getAbsoluteFile().getParentFile(), withoutEnding(report.getName())
                + "-parsed.jsonl");
    }

    // Takes file, the file of parsed requests. Returns each request in it, in order; none if there is no file; a line
    // that can't be read is left out. Throws IOException if the file can't be read.
    static List<ParsedRequest> read(final File file) throws IOException {
        if (!file.isFile()) {
            return Collections.emptyList();
        }
        final List<ParsedRequest> requests = new ArrayList<>();
        for (final String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
            try {
                requests.add(new ParsedRequest(Values.object(JsonText.parse(line), "a parsed request")));
            } catch (IllegalArgumentException cutOff) {
                // A line cut off as the start was stopped: the request is noted again next start.
            }
        }
        return requests;
    }

    String getMethod() {
        return method;
    }

    String getUrl() {
        return url;
    }

    String getType() {
        return type;
    }

    // What the generator is asked to build: the type, after the parser and a tab if the agent named one
    String getWanted() {
        return parser.isEmpty() ? type : parser + "\t" + type;
    }

    private static String withoutEnding(final String name) {
        return name.endsWith(".jsonl") ? name.substring(0, name.length() - ".jsonl".length()) : name;
    }

    // The URL's path, without its query, if the URL is under the server's address; else null
    String pathUnder(final String address) {
        if (!url.startsWith(address + "/")) {
            return null;
        }
        final String rest = url.substring(address.length());
        final int query = rest.indexOf('?');
        return query < 0 ? rest : rest.substring(0, query);
    }
}
