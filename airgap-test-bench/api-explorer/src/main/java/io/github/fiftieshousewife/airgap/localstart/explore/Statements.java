package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.EndpointSqlMapping;
import io.github.fiftieshousewife.airgap.localstart.explore.endpointsql.SqlFacts;
import io.github.fiftieshousewife.airgap.localstart.explore.record.GrowingFile;
import io.github.fiftieshousewife.airgap.localstart.explore.routes.Page;
import io.github.fiftieshousewife.airgap.localstart.explore.record.RanStatements;
import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The statements the application sent (calls-sql.jsonl): which a request made it send, and whether one no start sent
// before, what the explorer is rewarded for; whether one was refused or failed on the stand-in, which may be why a
// request failed; each that ran; and, once told to, the data of each table they read as they met it (see TableStates).
// Each time it reads only what the record gained since, up to its last whole line, as the application may be writing.
final class Statements {

    private static final Pattern STATEMENT = Pattern.compile("\"line\":\"statement\",\"id\":\"([^\"]+)\"");
    private static final Pattern TROUBLE = Pattern.compile("\"line\":\"(?:rejected|failed)\"");

    private final File file;
    private final GrowingFile record;
    private TableStates states;
    private EndpointSqlMapping map = EndpointSqlMapping.after("");
    private final Set<String> seen = new HashSet<>();
    private final Map<String, String> texts = new HashMap<>();
    private RanStatements lastRan = new RanStatements();
    private String lines = "";
    private List<String> firstSeen = new ArrayList<>();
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

    // As gained(), the lines also mapped to the endpoint sent to, with its parameters' values and the response's
    // status; the response, marked with whether its request ran any SQL (see lastGained for the SQL first seen)
    Page gained(final String endpoint, final Map<String, String> fields, final Page page) throws IOException {
        firstSeen = gained();
        map.sent(endpoint, fields, lines);
        map.responded(endpoint, page.getStatus());
        return page.withSqlRan(!lastRan.ofTheRequest().isEmpty());
    }

    List<String> lastGained() {
        return firstSeen;
    }

    // What the mapping shows of the SQL requests caused, and the tables the endpoint's queries found empty
    SqlFacts facts() {
        return map;
    }

    void writeMapping(final File folder) throws IOException {
        Files.write(new File(folder, EndpointSqlMapping.FILE).toPath(), map.json().getBytes(StandardCharsets.UTF_8));
    }

    // Statements that know those the record holds already, so the next read gives only what it gains from now
    static Statements fromNow(final File record) throws IOException {
        final Statements statements = new Statements(record);
        statements.gained();
        return statements;
    }

    // The SQL of each statement line gained since last asked: those the application first sent since it started
    List<String> gained() throws IOException {
        final List<String> sql = new ArrayList<>();
        unseen = 0;
        trouble = false;
        lastRan = lastRan.next();
        if (states != null) {
            states.gained();
        }
        lines = record.gained();
        for (final String line : lines.split("\n")) {
            trouble |= TROUBLE.matcher(line).find();
            lastRan.read(line);
            final Matcher statement = STATEMENT.matcher(line);
            if (statement.find()) {
                sql.add(sqlOf(statement.group(1), line));
            }
        }
        return sql;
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
        lastRan.ofTheRequest().forEach(id -> sql.add(texts.getOrDefault(id, "")));
        return sql;
    }

    // What a try found: its corrections, and on a 2xx the statements no start sent before, as new SQL on an error's
    // path is no sign that the next try gets further
    int foundIn(final Page page, final int corrections) {
        return corrections + (page.getStatus() / 100 == 2 ? unseen : 0);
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
