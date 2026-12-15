package io.github.fiftieshousewife.airgap.testbench.accepting;

import io.github.fiftieshousewife.airgap.agentapi.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

// One line for each thing a run built, accepted or not, appended so the project keeps every decision.
final class AcceptedLog {

    static final String FILE = "testing/airgap-accepted.jsonl";

    private final File file;
    private final Clock clock;

    AcceptedLog(final File file, final Clock clock) {
        this.file = file;
        this.clock = clock;
    }

    void add(final Built built, final String whyNot) throws IOException {
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("time", clock.instant().toString());
        line.put("what", built.getWhat());
        line.put("system", built.getSystem());
        line.put("accepted", whyNot == null);
        line.put(whyNot == null ? "into" : "why_not", whyNot == null ? relative(built.getKept()) : whyNot);
        Files.createDirectories(file.getAbsoluteFile().getParentFile().toPath());
        Files.write(file.toPath(), Collections.singletonList(JsonWriting.of(line)), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    // The kept file's path from the build's root, the folder this log's testing/ is in
    private String relative(final File kept) {
        final File root = file.getAbsoluteFile().getParentFile().getParentFile();
        return root.toPath().relativize(kept.getAbsoluteFile().toPath()).toString().replace(File.separatorChar, '/');
    }
}
