package io.github.fiftieshousewife.airgap.localstart.explore;

import io.github.fiftieshousewife.airgap.shared.json.JsonText;
import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The statements the agent has recorded the application sending (calls-sql.jsonl), so the explorer knows which a
// request made it send, and whether it sent one no start had sent before: what it is rewarded for. Each time it reads
// only what the record gained since, up to its last whole line, since the application may be writing the next; and
// whether a statement was refused or failed on the stand-in in that time, which may be why a request failed.
final class Statements {

    private static final Pattern STATEMENT = Pattern.compile("\"line\":\"statement\",\"id\":\"([^\"]+)\"");
    private static final Pattern TROUBLE = Pattern.compile("\"line\":\"(?:rejected|failed)\"");

    private final File record;
    private final Set<String> seen = new HashSet<>();
    private long read;
    private int unseen;
    private boolean trouble;

    Statements(final File record) {
        this.record = record;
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
        for (final String line : text().split("\n")) {
            trouble |= TROUBLE.matcher(line).find();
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
        return text == null ? id : text.toString();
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

    // The whole lines written since the last read; all of them again if the record was started afresh
    private String text() throws IOException {
        if (!record.isFile()) {
            return "";
        }
        try (RandomAccessFile file = new RandomAccessFile(record, "r")) {
            read = file.length() < read ? 0 : read;
            final byte[] bytes = new byte[(int) (file.length() - read)];
            file.seek(read);
            file.readFully(bytes);
            int whole = bytes.length;
            while (whole > 0 && bytes[whole - 1] != '\n') {
                whole--;
            }
            read += whole;
            return new String(bytes, 0, whole, StandardCharsets.UTF_8);
        }
    }
}
