package io.github.fiftieshousewife.airgap.localstart.servers;

import io.github.fiftieshousewife.airgap.localstart.files.TextFiles;
import io.github.fiftieshousewife.airgap.localstart.servers.mail.MailLog;
import io.github.fiftieshousewife.airgap.shared.json.JsonWriting;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every request the stand-in servers were sent, and what each answered: one JSON line each, in the order they came,
 * in the file the loop names ({@code FILE}, stand-in-exchanges.jsonl, in its folder), started afresh for each run of
 * the loop. Its format is
 * schema/airgap-stand-in-exchanges.schema.json. A body longer than {@code LONGEST} characters is cut there; a request
 * body is kept as text. A request's query and body are logged with each credential replaced (see {@code Secrets}).
 */
public final class Exchanges {

    public static final String FILE = "stand-in-exchanges.jsonl";
    static final int LONGEST = 65_536;

    private final File file;
    private final Clock clock;

    private Exchanges(final File file, final Clock clock) {
        this.file = file;
        this.clock = clock;
    }

    /**
     * @param file the file to write to, emptied now; null to write nothing
     * @param clock the time each exchange is noted at
     * @return the log
     * @throws IOException if the file can't be emptied
     */
    public static Exchanges into(final File file, final Clock clock) throws IOException {
        if (file != null) {
            TextFiles.write(file, Collections.<String>emptyList());
        }
        return new Exchanges(file, clock);
    }

    // Returns a log that writes nothing.
    static Exchanges none() {
        return new Exchanges(null, Clock.systemUTC());
    }

    // The folder the log is written in, or null for a log that writes nothing
    File folder() {
        return file == null ? null : file.getAbsoluteFile().getParentFile();
    }

    // Notes one exchange; one the file can't take is left out, since the start matters more than its log
    void note(final Exchange exchange) {
        if (file == null) {
            return;
        }
        final Map<String, Object> line = new LinkedHashMap<>();
        line.put("time", clock.instant().toString());
        line.putAll(exchange.fields());
        synchronized (this) {
            try {
                Files.write(file.toPath(), Collections.singletonList(JsonWriting.of(line)), StandardCharsets.UTF_8,
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException unwritable) {
                // An exchange the log can't take is left out of it; the stand-in server still answers
            }
        }
    }

    // The log of what the mail stand-ins take, in the same folder, emptied now
    MailLog mail() throws IOException {
        return MailLog.into(folder(), clock);
    }

    // This log, for one system's server
    Named named(final String system) {
        return new Named(system, this);
    }

    // A log, and the system whose server writes to it
    static final class Named {
        final String system;
        final Exchanges log;

        private Named(final String system, final Exchanges log) {
            this.system = system;
            this.log = log;
        }
    }

    static String cut(final String body) {
        return body.length() > LONGEST ? body.substring(0, LONGEST) : body;
    }
}
