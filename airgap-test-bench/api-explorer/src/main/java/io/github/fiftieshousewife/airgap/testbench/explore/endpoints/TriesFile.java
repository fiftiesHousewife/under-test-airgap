package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreatesRun;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.reading.TrySent;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.testbench.openapi.Sent;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

// Each request a POST endpoint's run sent, with its status and the codes the stand-in database rejected its SQL with,
// read from the lines the SQL record gained while it was sent, written to tries.jsonl in the endpoint's folder as it
// is sent (see schema/airgap-endpoint-tries.schema.json). The headers are left out, as they hold the login. The
// record holds each statement's rejection once a run, as it holds its SQL, so a statement rejected before, by an
// earlier request or run, that runs again is counted as rejected with the same code.
final class TriesFile implements CreatesRun.Sender {

    static final String SCHEMA = "https://raw.githubusercontent.com/fiftiesHousewife/under-test-airgap/main/schema/"
            + "airgap-endpoint-tries.schema.json";

    private static final int NOT_FOUND = 404;
    private static final String REJECTED = "\"line\":\"rejected\"";
    private static final String FAILED = "\"line\":\"failed\"";
    private static final Set<String> REJECTIONS = new HashSet<>(Arrays.asList("rejected", "failed"));
    private static final Set<String> RUNS = new HashSet<>(Arrays.asList("rejected", "failed", "ran"));
    private static final Set<String> RESULTS = new HashSet<>(Arrays.asList("values", "rows"));
    private static final Pattern RESULT = Pattern.compile("\\{\"line\":\"(?:values|rows)\",\"id\":\"([^\"]+)\"");
    private final CreatesRun.Sender sender;
    private final File file;
    private final GrowingFile record;
    private final Map<String, Integer> rejected = new HashMap<>();
    private final Map<String, Set<Integer>> statuses = new HashMap<>();
    private int sent;
    private final Map<String, Integer> lastStatuses = new HashMap<>();
    private final Map<String, List<Integer>> lastErrors = new HashMap<>();

    private TriesFile(final CreatesRun.Sender sender, final File file, final GrowingFile record) {
        this.sender = sender;
        this.file = file;
        this.record = record;
    }

    // Noting the rejections the record holds so far, a line at a time, then reading only the lines written after
    static TriesFile of(final CreatesRun.Sender sender, final File file, final File record) throws IOException {
        final GrowingFile growing = new GrowingFile(record);
        final TriesFile tries = new TriesFile(sender, file, growing);
        growing.eachGained(tries::noteBefore);
        return tries;
    }

    // A rejection noted; a statement that ran and gave a result since, its rejection cleared, as it then passed
    private void noteBefore(final String line) {
        if (line.contains(REJECTED) || line.contains(FAILED)) {
            noteRejection(Values.object(JsonText.parse(line), "the SQL record"));
        }
        final Matcher result = RESULT.matcher(line);
        if (result.lookingAt()) {
            rejected.remove(result.group(1));
        }
    }

    @Override
    public TrySent send(final String route, final Map<String, String> body, final Sent request) throws IOException {
        final TrySent response = sender.send(route, body, request);
        final List<Integer> errors = databaseErrors(record.gained());
        statuses.computeIfAbsent(route, ignored -> new HashSet<>()).add(response.getStatus());
        lastStatuses.put(route, response.getStatus());
        lastErrors.put(route, errors);
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("$schema", SCHEMA);
        line.put("route", route);
        line.put("method", request.getMethod());
        line.put("url", String.valueOf(request.getUrl()));
        line.put("body", request.getBody());
        line.put("status", response.getStatus());
        line.put("database_errors", errors);
        Files.write(file.toPath(), (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        sent++;
        return response;
    }

    int count() {
        return sent;
    }

    // Whether every try of the route responded 404, as a route the application didn't register does to any body
    boolean onlyNotFound(final String route) {
        return Collections.singleton(NOT_FOUND).equals(statuses.get(route));
    }

    // The status of the route's own last try, not of a request the run sent for another route, such as an action
    int lastTryStatus(final String route) {
        return lastStatuses.getOrDefault(route, 0);
    }

    List<Integer> lastTryErrors(final String route) {
        return lastErrors.getOrDefault(route, Collections.emptyList());
    }

    // The codes of the runs that failed, and of the statements rejected, now or before, that gave no result in the
    // try; a statement that gave one is no longer rejected
    private List<Integer> databaseErrors(final String lines) {
        final List<Map<?, ?>> read = Arrays.stream(lines.split("\n")).filter(line -> !line.trim().isEmpty())
                .map(line -> Values.object(JsonText.parse(line), "the SQL record")).collect(Collectors.toList());
        read.forEach(this::noteRejection);
        final Set<String> passed = read.stream().filter(line -> RESULTS.contains(Values.text(line, "line", "")))
                .map(line -> Values.text(line, "id", "")).collect(Collectors.toSet());
        final List<Integer> codes = read.stream().map(line -> codeIn(line, passed)).filter(code -> code != 0)
                .distinct().collect(Collectors.toList());
        passed.forEach(rejected::remove);
        return codes;
    }

    private void noteRejection(final Map<?, ?> line) {
        if (REJECTIONS.contains(Values.text(line, "line", ""))) {
            rejected.put(Values.text(line, "id", ""), Values.number(line, "code", 0));
        }
    }

    private int codeIn(final Map<?, ?> line, final Set<String> passed) {
        final String kind = Values.text(line, "line", "");
        final String id = Values.text(line, "id", "");
        if ("values".equals(kind)) {
            return Values.number(line, "failed", 0);
        }
        return RUNS.contains(kind) && !passed.contains(id) ? rejected.getOrDefault(id, 0) : 0;
    }
}
