package io.github.fiftieshousewife.airgap.testbench.explore.replay;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import io.github.fiftieshousewife.airgap.agentapi.json.JsonText;
import io.github.fiftieshousewife.airgap.agentapi.json.Values;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;

/**
 * Whether the application kept running started on an older agent than the one built: the agent's jar, which it names
 * in calls-run.json as it starts, written again since. A run then measures the old agent's records, so it is refused.
 */
public final class StaleAgent {

    static final String RUN_FILE = "calls-run.json";

    private StaleAgent() {
    }

    /**
     * @param loop the loop's folder, where the agent's run file is
     * @throws IOException if the run file can't be read
     */
    public static void refuseIfBuiltSince(final File loop) throws IOException {
        final File run = new File(loop, RUN_FILE);
        if (!run.isFile()) {
            return;
        }
        final Map<?, ?> started = Values.object(JsonText.parse(new String(Files.readAllBytes(run.toPath()),
                StandardCharsets.UTF_8)), RUN_FILE);
        final String jar = Values.text(started, "agent_jar", "");
        if (isWrittenSince(jar, Values.text(started, "agent_built", ""))) {
            throw new IllegalStateException(String.format(Locale.ROOT, "airgap: the agent %s was built again after"
                    + " the application started, so a run would measure the older agent: start the application again",
                    jar));
        }
    }

    @SuppressFBWarnings(value = "PATH_TRAVERSAL_IN", justification = "The jar the agent named as it started")
    private static boolean isWrittenSince(final String jar, final String built) {
        return !jar.isEmpty() && !built.isEmpty()
                && new File(jar).lastModified() > Instant.parse(built).toEpochMilli();
    }
}
