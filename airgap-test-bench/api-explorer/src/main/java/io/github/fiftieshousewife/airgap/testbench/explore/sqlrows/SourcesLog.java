package io.github.fiftieshousewife.airgap.testbench.explore.sqlrows;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.testbench.explore.creates.values.FieldSource;
import io.github.fiftieshousewife.airgap.testbench.explore.rules.ShownRules;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Where the values the creates sent came from, one JSON line each in {@code explore-sources.jsonl}, beside the
 * explorer's log of requests (schema/airgap-explore-sources.schema.json). A create's fields line holds what each
 * field may be sent: its type, example, the constants it is limited to, its limits and whether it is required, so a
 * value fitted to them shows why. A try's line holds the create, the id of its request in that log, and the source of
 * each field's value: the state the field was in (its marker, its example, a plain value, a row's id and so on), and
 * where the tries hold it, the value's source, how it was fitted to the field's rules, and a row's key's row. A
 * try's rules line holds each rule the create's model held for each field sent, where it was read and whether the
 * value sent met it (see RulesShown). A row's line holds a row the explorer made with SQL: the create that asked, the
 * table, the conditions the row was made to meet, and the key the database gave it, or why the database didn't take
 * it. Each run of the loop adds to it; it starts afresh with the explorer's log of
 * requests (see ExploreLog). A log with no folder writes nothing.
 */
public final class SourcesLog {

    public static final String FILE = "explore-sources.jsonl";
    private final File file;
    private Supplier<String> asking = () -> "";

    /** @param folder the loop's folder, where the explorer's log of requests is; null for a log that writes nothing */
    public SourcesLog(final File folder) {
        this.file = folder == null ? null : new File(folder, FILE);
    }

    /** @param create the create asking for rows as each is made @return this log */
    public SourcesLog askedBy(final Supplier<String> create) {
        this.asking = create;
        return this;
    }

    /**
     * @param create the create, before its first try
     * @param fields what each field may be sent, by its name
     */
    public void fields(final String create, final Map<String, Map<String, Object>> fields) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("line", "fields");
        line.put("create", create);
        line.put("fields", new LinkedHashMap<>(fields));
        written(line);
    }

    /**
     * @param create the create that sent the try
     * @param requestId the id of its request in the explorer's log of requests
     * @param sources where each field's value came from, by the field's name
     */
    public void tried(final String create, final String requestId, final Map<String, FieldSource> sources) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("line", "try");
        line.put("create", create);
        line.put("request_id", requestId);
        final Map<String, Object> shown = new LinkedHashMap<>();
        sources.forEach((field, source) -> shown.put(field, source.shown()));
        line.put("sources", shown);
        written(line);
    }

    /**
     * @param create the create that sent the try
     * @param requestId the id of its request in the explorer's log of requests
     * @param rules the rules the create's model held for each field sent, and their version
     */
    public void ruled(final String create, final String requestId, final ShownRules rules) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("line", "rules");
        line.put("create", create);
        line.put("request_id", requestId);
        line.put("version", rules.getVersion());
        line.put("fields", new LinkedHashMap<>(rules.getFields()));
        written(line);
    }

    /**
     * @param asked the conditions the row was made for, the column looked up by holding the value looked for
     * @param id the key the database gave the row
     */
    public void made(final RowConditions asked, final String id) {
        final Map<String, Object> line = rowOf(asked);
        line.put("id", id);
        written(line);
    }

    /**
     * @param asked the conditions the row was to be made for
     * @param failure why the database didn't take the row
     */
    public void failed(final RowConditions asked, final String failure) {
        final Map<String, Object> line = rowOf(asked);
        line.put("failure", failure);
        written(line);
    }

    private Map<String, Object> rowOf(final RowConditions asked) {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("line", "row");
        line.put("create", asking.get());
        line.put("table", asked.getTable());
        line.put("looked_up_by", asked.getLookedUpBy());
        line.put("conditions", new LinkedHashMap<>(asked.getOwn()));
        return line;
    }

    private void written(final Map<String, Object> line) {
        if (file == null) {
            return;
        }
        try {
            Files.write(file.toPath(), (JsonWriting.of(line) + "\n").getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException unwritten) {
            throw new UncheckedIOException(unwritten);
        }
    }
}
