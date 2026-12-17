package io.github.fiftieshousewife.airgap.testbench.explore.tables;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.testbench.files.JsonLines;
import io.github.fiftieshousewife.airgap.testbench.files.TextFiles;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The class of each table the application holds, by what the explorer's run did to it: reference, rows at the start
 * and written by no request; configuration, rows at the start and written by some; transactional, none at the start
 * and written; empty, neither. With the rows each held at the start and how many requests read and wrote it, in
 * <report>-tables.json beside the behaviours (schema/airgap-tables.schema.json), from the states the stand-in kept as
 * the explorer started, <report>-data-start.jsonl. Reads and writes are counted by the table's name.
 */
public final class TableClasses {

    private static final Pattern STATE_PARTS = Pattern.compile("[/@]");
    private static final String RECORD_ENDING = "-sql.jsonl";

    private TableClasses() {
    }

    /**
     * record: <report>-sql.jsonl; nothing is written if the stand-in kept no states at the start
     */
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the SQL record the loop names")
    public static void write(final File record, final File behaviours) throws IOException {
        final String stem = record.getPath().substring(0, record.getPath().length() - RECORD_ENDING.length());
        final List<String> start = JsonLines.texts(new File(stem + "-data-start.jsonl"), "data");
        if (start.isEmpty() || !behaviours.isFile()) {
            return;
        }
        final List<?> explored = Values.list(Values.object(JsonText.parse(TextFiles.read(behaviours)),
                behaviours.getName()), "behaviours");
        final Map<String, Integer> reads = counted(explored, "reads");
        final Map<String, Integer> writes = counted(explored, "writes");
        final List<Map<String, Object>> tables = new ArrayList<>();
        start.forEach(state -> tables.add(classed(state, reads, writes)));
        final Map<String, Object> file = new LinkedHashMap<>();
        file.put("tables", tables);
        TextFiles.write(new File(stem + "-tables.json"), JsonWriting.of(file) + "\n");
    }

    // How many behaviours name each table under the key
    private static Map<String, Integer> counted(final List<?> behaviours, final String key) {
        final Map<String, Integer> counts = new HashMap<>();
        behaviours.forEach(each -> Values.texts((Map<?, ?>) each, key).forEach(table -> counts.merge(table, 1,
                Integer::sum)));
        return counts;
    }

    private static Map<String, Object> classed(final String state, final Map<String, Integer> reads,
            final Map<String, Integer> writes) {
        final String[] parts = STATE_PARTS.split(state, -1);
        final long rows = rowsIn(parts[2]);
        final int written = writes.getOrDefault(parts[1], 0);
        final Map<String, Object> table = new LinkedHashMap<>();
        table.put("database", parts[0]);
        table.put("table", parts[1]);
        table.put("class", rows > 0 ? (written > 0 ? "configuration" : "reference")
                : (written > 0 ? "transactional" : "empty"));
        table.put("rows_at_start", rows);
        table.put("read_by", reads.getOrDefault(parts[1], 0));
        table.put("written_by", written);
        return table;
    }

    /**
     * 1-40,42: 41; a next identity value after the ranges, #57, isn't counted
     */
    public static long rowsIn(final String ranges) {
        long rows = 0;
        for (final String range : ranges.split("#", 2)[0].split(",")) {
            if (!range.isEmpty()) {
                final String[] ends = range.split("-");
                rows += Long.parseLong(ends[ends.length - 1]) - Long.parseLong(ends[0]) + 1;
            }
        }
        return rows;
    }
}
