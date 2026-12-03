package io.github.fiftieshousewife.airgap.localstart.explore;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The statements the agent has recorded the application sending (calls-sql.jsonl), by their ids, so the explorer
// knows when a request made it send one it hadn't sent before: what it is rewarded for.
final class Statements {

    private static final Pattern STATEMENT = Pattern.compile("\"line\":\"statement\",\"id\":\"([^\"]+)\"");

    private final File record;
    private final Set<String> seen = new HashSet<>();

    Statements(final File record) {
        this.record = record;
    }

    // How many statements the record has that it didn't when last asked
    int newOnes() throws IOException {
        if (!record.isFile()) {
            return 0;
        }
        final int before = seen.size();
        final Matcher statement = STATEMENT.matcher(new String(Files.readAllBytes(record.toPath()),
                StandardCharsets.UTF_8));
        while (statement.find()) {
            seen.add(statement.group(1));
        }
        return seen.size() - before;
    }

    int count() {
        return seen.size();
    }
}
