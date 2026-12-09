package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.EndpointSqlMapping;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The statements the agent has recorded the application sending (calls-sql.jsonl), so the explorer knows which a
// request made it send, and whether it sent one no start had sent before: what it is rewarded for. Each time it reads
// only what the record gained since, up to its last whole line, since the application may be writing the next; and
// whether a statement was refused or failed on the stand-in in that time, which may be why a request failed; and each
// statement that ran in that time, from the line the agent writes each time one runs; and, once told to, the data of
// each table they read as they met it (see TableStates).
final class Statements {

    private static final Pattern STATEMENT = Pattern.compile("\"line\":\"statement\",\"id\":\"([^\"]+)\"");
    private static final Pattern TROUBLE = Pattern.compile("\"line\":\"(?:rejected|failed)\"");
    private static final Pattern RAN_LINE = Pattern.compile("\"line\":\"ran\",\"id\":\"([^\"]+)\"");

    private final File file;
    private final GrowingFile record;
    private TableStates states;
    private EndpointSqlMapping map;
    private final Set<String> seen = new HashSet<>();
    private final Map<String, String> texts = new HashMap<>();
    private final Set<String> ranIds = new LinkedHashSet<>();
    private String lines = "";
    private int unseen;
    private boolean trouble;

    Statements(final File record) {
        this.file = record;
        this.record = new GrowingFile(record);
    }

    // The same, keeping from now the data each table met (see TableStates)
    Statements meetingData() throws IOException {
        states = TableStates.fromNow(file);
        return this;
    }

    // The same, mapping from now each endpoint to the SQL its requests caused (see EndpointSqlMapping)
    Statements mapping() throws IOException {
        map = EndpointSqlMapping.after(file);
        return this;
    }

    // As gained(), the lines read also mapped to the endpoint a request was sent to, with its parameters' values and
    // the status it responded with
    List<String> gained(final String endpoint, final Map<String, String> fields, final int status) throws IOException {
        final List<String> sql = gained();
        if (map != null) {
            map.sent(endpoint, fields, lines);
            map.responded(endpoint, status);
        }
        return sql;
    }

    // Writes the mapping, if there is one, into the folder
    void writeMapping(final File folder) throws IOException {
        if (map != null) {
            Files.write(new File(folder, EndpointSqlMapping.FILE).toPath(),
                    map.json().getBytes(StandardCharsets.UTF_8));
        }
    }

    // Statements that know those the record holds already, so the next read gives only what it gains from now
    static Statements fromNow(final File record) throws IOException {
        final Statements statements = new Statements(record);
        statements.gained();
        return statements;
    }

    // The SQL of each statement line the record gained since last asked: as the agent writes a statement once a run,
    // those the application sent for the first time since it started
    List<String> gained() throws IOException {
        final List<String> sql = new ArrayList<>();
        unseen = 0;
        trouble = false;
        ranIds.clear();
        if (states != null) {
            states.gained();
        }
        lines = record.gained();
        for (final String line : lines.split("\n")) {
            trouble |= TROUBLE.matcher(line).find();
            ranIn(line);
            final Matcher statement = STATEMENT.matcher(line);
            if (statement.find()) {
                sql.add(sqlOf(statement.group(1), line));
            }
        }
        return sql;
    }

    private void ranIn(final String line) {
        final Matcher once = RAN_LINE.matcher(line);
        if (once.find()) {
            ranIds.add(once.group(1));
        }
    }

    // The statement's SQL, or its id if the line has none; counted if no start had sent it before
    private String sqlOf(final String id, final String line) {
        unseen += seen.add(id) ? 1 : 0;
        final Object text = ((Map<?, ?>) JsonText.parse(line)).get("sql");
        texts.put(id, text == null ? "" : text.toString());
        return text == null ? id : text.toString();
    }

    // The tables the statements that ran in that time read and wrote, and the data of those read as they met it
    TableUse used() {
        final TableUse used = TableUse.of(ran());
        return states == null ? used : used.meeting(states);
    }

    // The SQL of each statement the application ran while the lines last gained were written, once each
    List<String> ran() {
        final List<String> sql = new ArrayList<>();
        ranIds.forEach(id -> sql.add(texts.getOrDefault(id, "")));
        return sql;
    }

    // How many of those last gained no start of the loop had sent before
    int fresh() {
        return unseen;
    }

    // Whether a statement was refused or failed among those lines
    boolean troubled() {
        return trouble;
    }

    int count() {
        return seen.size();
    }
}
