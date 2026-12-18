package io.github.fiftieshousewife.airgap.testbench.explore.mismatches;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.CreateResults;
import io.github.fiftieshousewife.airgap.testbench.files.JsonLines;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The rework the value source needs, read from a drive's logs once its creates end, a line for each in FILE in the
 * loop's folder (schema/airgap-value-mismatches.schema.json). A {@code broken} line is a value a try sent that broke a
 * effective rule its create's model held: the value source should have met it. An {@code unexplained} line is the last
 * try of a create that ended failed, whose values met every effective rule: the model lacks the rule the failure
 * shows.
 */
public final class ValueMismatches {

    public static final String FILE = "value-mismatches.jsonl";
    private static final int LONGEST = 2000;

    private ValueMismatches() {
    }

    /**
     * Writes the list from a drive's logs, as the drive does once its creates end.
     *
     * @param arguments the loop's folder, which holds {@code explore.jsonl} and {@code explore-sources.jsonl}
     * @throws IOException if a log can't be read or the list written
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The folder the person running it names")
    public static void main(final String... arguments) throws IOException {
        final File loop = new File(arguments[0]);
        written(new File(loop, "explore.jsonl"), new File(loop, "explore-sources.jsonl"));
    }

    /**
     * @param log the explorer's log of each request, {@code explore.jsonl}, beside the creates' results
     * @param sources the log of where each try's values came from, with each try's rules line
     * @return the console's rows summing the list up
     * @throws IOException if a log can't be read or the list written
     */
    public static List<String> written(final File log, final File sources) throws IOException {
        final File loop = log.getAbsoluteFile().getParentFile();
        final List<RulesLine> rules = RulesLine.in(sources);
        final Map<String, Map<?, ?>> tries = byRequest(log);
        final List<Map<String, Object>> lines = new ArrayList<>();
        rules.forEach(line -> lines.addAll(broken(line, Values.textMap(tried(tries, line), "values"))));
        final Set<String> failed = failed(new File(loop, CreateResults.FILE));
        lastTries(rules).stream()
                .filter(line -> failed.contains(line.getCreate()) && line.metEveryRule())
                .forEach(line -> lines.add(unexplained(line, tried(tries, line))));
        final StringBuilder text = new StringBuilder();
        lines.forEach(line -> text.append(JsonWriting.of(line)).append('\n'));
        Files.write(new File(loop, FILE).toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
        return MismatchSummary.of(rules.size(), lines);
    }

    private static List<Map<String, Object>> broken(final RulesLine line, final Map<String, String> values) {
        final List<Map<String, Object>> broken = new ArrayList<>();
        line.getFields().forEach((path, rules) -> rules.stream().filter(HeldRule::isBroken).forEach(rule -> {
            final Map<String, Object> mismatch = about("broken", line);
            mismatch.put("field", path);
            mismatch.put("value", values.getOrDefault(path, ""));
            mismatch.put("rule", rule.shown());
            broken.add(mismatch);
        }));
        return broken;
    }

    private static Map<String, Object> unexplained(final RulesLine line, final Map<?, ?> tried) {
        final Map<String, Object> mismatch = about("unexplained", line);
        final Object status = tried.get("status");
        mismatch.put("status", status instanceof Number ? ((Number) status).intValue() : 0);
        final String response = Values.text(tried, "response", "");
        mismatch.put("response", response.length() > LONGEST ? response.substring(0, LONGEST) : response);
        mismatch.put("values", Values.textMap(tried, "values"));
        return mismatch;
    }

    private static Map<String, Object> about(final String kind, final RulesLine line) {
        final Map<String, Object> mismatch = new LinkedHashMap<>();
        mismatch.put("kind", kind);
        mismatch.put("create", line.getCreate());
        mismatch.put("request_id", line.getRequestId());
        return mismatch;
    }

    // Each create's last try, in the order the creates ended
    private static List<RulesLine> lastTries(final List<RulesLine> rules) {
        final Map<String, RulesLine> last = new LinkedHashMap<>();
        rules.forEach(line -> last.put(line.getCreate(), line));
        return new ArrayList<>(last.values());
    }

    private static Set<String> failed(final File results) throws IOException {
        return JsonLines.objects(results).stream()
                .filter(line -> "failed".equals(line.get("ended")))
                .map(line -> String.valueOf(line.get("create")))
                .collect(Collectors.toSet());
    }

    private static Map<?, ?> tried(final Map<String, Map<?, ?>> tries, final RulesLine line) {
        return tries.getOrDefault(line.getRequestId(), Collections.emptyMap());
    }

    private static Map<String, Map<?, ?>> byRequest(final File log) throws IOException {
        final Map<String, Map<?, ?>> tries = new HashMap<>();
        JsonLines.objects(log).stream()
                .filter(line -> line.get("request_id") != null)
                .forEach(line -> tries.put(String.valueOf(line.get("request_id")), line));
        return tries;
    }
}
