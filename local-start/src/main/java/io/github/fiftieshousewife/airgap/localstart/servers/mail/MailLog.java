package io.github.fiftieshousewife.airgap.localstart.servers.mail;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.standins.mail.MailSink;
import io.github.fiftieshousewife.airgap.standins.mail.MailText;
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

// Every message the mail stand-ins were sent: one JSON line each, in the order they came, in MailServers.LOG in the
// loop's folder, started afresh for each run of the loop (schema/airgap-stand-in-mail.schema.json). A message longer
// than LONGEST characters is cut there, as the exchanges' log cuts a body. It is kept whole otherwise, as the codes
// and keys an application mails are what the explorer reads it for.
public final class MailLog implements MailSink {

    private static final int LONGEST = 65_536;

    private final File file;
    private final Clock clock;
    private final String system;

    private MailLog(final File file, final Clock clock, final String system) {
        this.file = file;
        this.clock = clock;
        this.system = system;
    }

    /**
     * @param folder the loop's folder, or null to write nothing
     * @param clock the clock each message's time is read from
     * @return the log, emptied for the run
     * @throws IOException if the file can't be emptied
     */
    public static MailLog into(final File folder, final Clock clock) throws IOException {
        final File file = folder == null ? null : new File(folder, MailServers.LOG);
        if (file != null) {
            TextFiles.write(file, Collections.<String>emptyList());
        }
        return new MailLog(file, clock, "");
    }

    Clock timeSource() {
        return clock;
    }

    // This log, for one system's server
    MailLog named(final String name) {
        return new MailLog(file, clock, name);
    }

    // Notes one message; one the file can't take is left out, since the start matters more than its log
    @Override
    public void taken(final String from, final List<String> to, final String message) {
        if (file == null) {
            return;
        }
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("time", clock.instant().toString());
        line.put("system", system);
        line.put("from", from);
        line.put("to", to);
        line.put("subject", MailText.subjectOf(message));
        line.put("message", message.length() > LONGEST ? message.substring(0, LONGEST) : message);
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
