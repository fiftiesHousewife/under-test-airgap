package io.github.fiftieshousewife.airgap.localstart.explore;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.localstart.files.Folders;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

// The data of each table the explorer's requests met, as the stand-in writes it out (calls-data.jsonl, its files in
// calls-data): the stand-in writes out nothing until the explorer makes that folder, afresh, as it starts. A table is
// written out before the first statement that names it after a write, so a request's first file for a table holds the
// data it met; one written out by no request since the application started holds its reference data, and needs none.
final class TableStates {

    private static final String SCHEMA = "~schema";
    private static final String RECORD_ENDING = "-sql.jsonl";

    private final GrowingFile log;
    private final Map<String, String> current = new HashMap<>();
    private Map<String, String> metNow = new HashMap<>();
    private final Set<String> writtenSince = new HashSet<>();
    private final Map<String, Integer> writtenOutNow = new HashMap<>();

    private TableStates(final File log) {
        this.log = new GrowingFile(log);
    }

    // Beside the SQL record, calls-sql.jsonl: its folder made afresh, and its log emptied, so the stand-in starts
    // writing out the data from now
    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "Beside the SQL record, in the loop's own folder")
    static TableStates fromNow(final File record) throws IOException {
        final String stem = stemOf(record);
        final File log = new File(stem + "-data.jsonl");
        final Path folder = new File(stem + "-data").toPath();
        Folders.removed(folder);
        Files.deleteIfExists(log.toPath());
        Files.createDirectories(folder);
        return new TableStates(log);
    }

    // The record's path without its ending, the report's own: <report>-sql.jsonl gives <report>
    static String stemOf(final File record) {
        return record.getPath().substring(0, record.getPath().length() - RECORD_ENDING.length());
    }

    // Reads what the log gained in the last request: the first file for each table is the data it met
    void gained() throws IOException {
        metNow = new HashMap<>();
        writtenOutNow.clear();
        for (final String line : log.gained().split("\n")) {
            if (!line.isEmpty()) {
                final Map<?, ?> json = (Map<?, ?>) JsonText.parse(line);
                final String data = String.valueOf(json.get("data"));
                final Object named = json.get("table");
                final String table = SCHEMA.equals(named) ? data.substring(0, data.indexOf('@'))
                        : String.valueOf(named);
                metNow.putIfAbsent(table, data);
                current.put(table, data);
                writtenSince.remove(table);
                writtenOutNow.merge(table, 1, Integer::sum);
            }
        }
    }

    // The data the last request met: the schema's changes so far, in each database that had any (see StartChecks for
    // the tests that need them); each table written out as it ran, those its statements named and those a foreign key
    // tied to one it wrote, which the database checked with no statement naming them; and each other table it read, as
    // last written out, unless a request wrote it since, as then that state is older than the rows the request read; a
    // table written out twice in the request that wrote it was written out after the write, as the first unmarks it.
    // None for a table at its reference data.
    Set<String> metBy(final Collection<String> tables, final Collection<String> written) {
        final Set<String> met = new TreeSet<>(metNow.values());
        current.entrySet().stream().filter(each -> each.getKey().endsWith("/" + SCHEMA)
                && !metNow.containsKey(each.getKey())).forEach(each -> met.add(each.getValue()));
        tables.stream().map(this::lastWrittenOut).filter(data -> !data.isEmpty()).forEach(met::add);
        written.stream().filter(table -> writtenOutNow.getOrDefault(table, 0) < 2).forEach(writtenSince::add);
        return met;
    }

    private String lastWrittenOut(final String table) {
        return metNow.containsKey(table) || writtenSince.contains(table) ? "" : current.getOrDefault(table, "");
    }
}
