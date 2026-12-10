package io.github.fiftieshousewife.airgap.localstart.secondstart;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.files.JsonLines;
import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.IntStream;

// Each table's rows at a start, from the start's log, <stem>-data-start.jsonl, and the versions the stand-in wrote,
// <stem>-data/<database>/<table>/<first number>.csv: by <database>/<table>, each row its values by column
final class StartRows {

    static final String START_LOG = "-data-start.jsonl";
    private static final String ROW = "AIRGAP_ROW";

    private StartRows() {
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the start's log, as the stand-in named")
    static Map<String, List<Map<String, String>>> of(final File startLog) throws IOException {
        final String path = startLog.getPath();
        final File folder = new File(path.substring(0, path.length() - START_LOG.length()) + "-data");
        final Map<String, List<Map<String, String>>> tables = new TreeMap<>();
        for (final String state : JsonLines.texts(startLog, "data")) {
            final int at = state.indexOf('@');
            final String table = state.substring(0, at);
            tables.put(table, rowsIn(new File(folder, table), Ranges.of(state.substring(at + 1).split("#", 2)[0])));
        }
        return tables;
    }

    private static List<Map<String, String>> rowsIn(final File table, final Ranges ranges) throws IOException {
        final List<Map<String, String>> rows = new ArrayList<>();
        final File[] versions = table.listFiles(file -> file.getName().endsWith(".csv"));
        for (final File each : versions == null ? new File[0] : versions) {
            final List<List<String>> lines = Csv.rows(TextFiles.read(each));
            final List<String> header = lines.isEmpty() ? new ArrayList<>() : lines.get(0);
            final int number = header.indexOf(ROW);
            lines.stream().skip(1).filter(line -> ranges.hold(Long.parseLong(line.get(number))))
                    .forEach(line -> rows.add(valuesOf(header, line, number)));
        }
        return rows;
    }

    private static Map<String, String> valuesOf(final List<String> header, final List<String> line, final int number) {
        // Collected with put, not toMap, which can't hold a null
        return IntStream.range(0, header.size()).filter(column -> column != number).collect(HashMap::new,
                (values, column) -> values.put(header.get(column), line.get(column)), Map::putAll);
    }
}
