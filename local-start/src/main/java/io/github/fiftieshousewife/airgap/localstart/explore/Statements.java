package io.github.fiftieshousewife.airgap.localstart.explore;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The statements the agent has recorded the application sending (calls-sql.jsonl), by their ids, so the explorer
// knows when a request made it send one it hadn't sent before: what it is rewarded for. Each time it reads only what
// the record gained since, up to its last whole line, since the application may be writing the next.
final class Statements {

    private static final Pattern STATEMENT = Pattern.compile("\"line\":\"statement\",\"id\":\"([^\"]+)\"");

    private final File record;
    private final Set<String> seen = new HashSet<>();
    private long read;

    Statements(final File record) {
        this.record = record;
    }

    // How many statements the record has that it didn't when last asked
    int newOnes() throws IOException {
        final int before = seen.size();
        final Matcher statement = STATEMENT.matcher(gained());
        while (statement.find()) {
            seen.add(statement.group(1));
        }
        return seen.size() - before;
    }

    int count() {
        return seen.size();
    }

    // The whole lines written since the last read; all of them again if the record was started afresh
    private String gained() throws IOException {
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
