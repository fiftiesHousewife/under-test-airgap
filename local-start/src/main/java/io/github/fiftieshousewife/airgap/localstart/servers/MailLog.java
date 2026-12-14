package io.github.fiftieshousewife.airgap.localstart.servers;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Every message the mail stand-ins were sent: one JSON line each, in the order they came, in FILE in the loop's
// folder, started afresh for each run of the loop (schema/airgap-stand-in-mail.schema.json). A message longer than
// Exchanges.LONGEST characters is cut there. It is kept whole otherwise, as the codes and keys an application mails
// are what the explorer reads it for.
final class MailLog {

    static final String FILE = "stand-in-mail.jsonl";

    private final File file;
    private final Clock clock;
    private final String system;

    private MailLog(final File file, final Clock clock, final String system) {
        this.file = file;
        this.clock = clock;
        this.system = system;
    }

    // Takes folder, the loop's folder, or null to write nothing. Throws IOException if the file can't be emptied.
    static MailLog into(final File folder, final Clock clock) throws IOException {
        final File file = folder == null ? null : new File(folder, FILE);
        if (file != null) {
            TextFiles.write(file, Collections.<String>emptyList());
        }
        return new MailLog(file, clock, "");
    }

    // This log, for one system's server
    MailLog named(final String name) {
        return new MailLog(file, clock, name);
    }

    // Notes one message; one the file can't take is left out, since the start matters more than its log
    void note(final String from, final List<String> to, final String message) {
        if (file == null) {
            return;
        }
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("time", clock.instant().toString());
        line.put("system", system);
        line.put("from", from);
        line.put("to", to);
        line.put("subject", MailText.subjectOf(message));
        line.put("message", Exchanges.cut(message));
        synchronized (MailLog.class) {
            try {
                Files.write(file.toPath(), Collections.singletonList(JsonWriting.of(line)), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException unwritable) {
                // A message the log can't take is left out of it; the stand-in still takes it
            }
        }
    }
}
