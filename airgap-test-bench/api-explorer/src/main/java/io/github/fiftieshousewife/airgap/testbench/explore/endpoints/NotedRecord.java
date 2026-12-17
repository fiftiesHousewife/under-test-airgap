package io.github.fiftieshousewife.airgap.testbench.explore.endpoints;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import io.github.fiftieshousewife.airgap.testbench.explore.record.GrowingFile;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// The SQL record read as it grows, and each statement it holds rejected that gave no result since, by the statement's
// id: shared by every endpoint's run, so each reads only the lines written since the one before, not the whole record
final class NotedRecord {

    private static final String REJECTED = "\"line\":\"rejected\"";
    private static final String FAILED = "\"line\":\"failed\"";
    private static final Set<String> REJECTIONS = new HashSet<>(Arrays.asList("rejected", "failed"));
    private static final Pattern RESULT = Pattern.compile("\\{\"line\":\"(?:values|rows)\",\"id\":\"([^\"]+)\"");
    private final GrowingFile record;
    private final Map<String, Integer> rejected = new HashMap<>();

    NotedRecord(final File record) {
        this.record = new GrowingFile(record);
    }

    // Notes the rejections in the lines written since it was last read
    NotedRecord caughtUp() throws IOException {
        record.eachGained(this::noteBefore);
        return this;
    }

    String gained() throws IOException {
        return record.gained();
    }

    void noteRejection(final Map<?, ?> line) {
        if (REJECTIONS.contains(Values.text(line, "line", ""))) {
            rejected.put(Values.text(line, "id", ""), Values.number(line, "code", 0));
        }
    }

    int rejection(final String id) {
        return rejected.getOrDefault(id, 0);
    }

    void passed(final Collection<String> ids) {
        ids.forEach(rejected::remove);
    }

    // A rejection noted; a statement that ran and gave a result since, its rejection cleared, as it then passed
    private void noteBefore(final String line) {
        if (line.contains(REJECTED) || line.contains(FAILED)) {
            noteRejection(Values.object(JsonText.parse(line), "the SQL record"));
        }
        final Matcher result = RESULT.matcher(line);
        if (result.lookingAt()) {
            rejected.remove(result.group(1));
        }
    }
}
